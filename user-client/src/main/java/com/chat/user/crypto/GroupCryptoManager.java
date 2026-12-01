package com.chat.user.crypto;

import com.chat.common.dto.encryption.EncryptedMessageContent;
import com.chat.common.dto.encryption.EncryptionAlgorithms;
import com.chat.common.dto.encryption.RecipientKeyEnvelope;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.NamedParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.security.interfaces.XECPublicKey;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Client-owned X25519 identity, HPKE envelopes, and AES-GCM group-message keys. */
public final class GroupCryptoManager {
  private static final byte[] PUBLIC_KEY_PREFIX =
      new byte[] {0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x6e, 0x03, 0x21, 0x00};
  private static final byte[] VAULT_MAGIC = new byte[] {'C', 'G', 'K', '1'};
  private static final int SALT_BYTES = 16;
  private static final int NONCE_BYTES = 12;
  private static final int PBKDF2_ITERATIONS = 310_000;
  private static final int MAX_VAULT_BYTES = 8 * 1024 * 1024;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final Path vaultPath;
  private byte[] salt;
  private SecretKey vaultKey;
  private final Map<Long, Map<Integer, byte[]>> groupKeys = new HashMap<>();
  private KeyPair identity;

  public GroupCryptoManager(long userId, char[] password)
      throws IOException, GeneralSecurityException {
    if (userId <= 0 || password == null || password.length == 0) {
      throw new IllegalArgumentException("A signed-in user and password are required");
    }
    Path directory = Path.of(System.getProperty("user.home"), ".chat-system", "keys");
    Files.createDirectories(directory);
    vaultPath = directory.resolve(userId + ".vault");
    byte[] storedSalt = readSalt(vaultPath);
    salt = storedSalt == null ? randomBytes(SALT_BYTES) : storedSalt;
    try {
      vaultKey = deriveVaultKey(password, salt);
      if (Files.exists(vaultPath)) {
        loadVault();
      }
    } finally {
      Arrays.fill(password, '\0');
    }
  }

  public synchronized boolean hasIdentity() {
    return identity != null;
  }

  public synchronized byte[] publicKey() throws GeneralSecurityException, IOException {
    ensureIdentity();
    return rawPublicKey(identity.getPublic());
  }

  public synchronized int latestGroupKeyVersion(long groupId) {
    Map<Integer, byte[]> versions = groupKeys.get(groupId);
    return versions == null ? 0 : versions.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
  }

  public synchronized boolean hasGroupKey(long groupId, int version) {
    Map<Integer, byte[]> versions = groupKeys.get(groupId);
    return versions != null && versions.containsKey(version);
  }

  public synchronized void changeVaultPassword(char[] newPassword)
      throws IOException, GeneralSecurityException {
    if (newPassword == null || newPassword.length == 0) {
      throw new IllegalArgumentException("A non-empty vault password is required");
    }
    byte[] previousSalt = salt;
    SecretKey previousKey = vaultKey;
    byte[] replacementSalt = randomBytes(SALT_BYTES);
    try {
      vaultKey = deriveVaultKey(newPassword, replacementSalt);
      salt = replacementSalt;
      if (Files.exists(vaultPath) || identity != null || !groupKeys.isEmpty()) {
        saveVault();
      }
      Arrays.fill(previousSalt, (byte) 0);
    } catch (IOException | GeneralSecurityException exception) {
      salt = previousSalt;
      vaultKey = previousKey;
      Arrays.fill(replacementSalt, (byte) 0);
      throw exception;
    } finally {
      Arrays.fill(newPassword, '\0');
    }
  }

  public synchronized void storeGroupKey(long groupId, int version, byte[] groupKey)
      throws IOException, GeneralSecurityException {
    if (groupId <= 0 || version <= 0 || groupKey.length != 32) {
      throw new IllegalArgumentException("Group-key metadata is invalid");
    }
    groupKeys.computeIfAbsent(groupId, ignored -> new HashMap<>()).put(version, groupKey.clone());
    saveVault();
  }

  public synchronized EncryptedMessageContent encryptMessage(
      long groupId, int version, String plaintext) throws GeneralSecurityException {
    byte[] key = getGroupKey(groupId, version);
    byte[] nonce = randomBytes(NONCE_BYTES);
    byte[] encrypted =
        aesGcm(
            true,
            new SecretKeySpec(key, "AES"),
            nonce,
            null,
            plaintext.getBytes(StandardCharsets.UTF_8));
    int ciphertextLength = encrypted.length - 16;
    return new EncryptedMessageContent(
        version,
        Arrays.copyOf(encrypted, ciphertextLength),
        nonce,
        Arrays.copyOfRange(encrypted, ciphertextLength, encrypted.length));
  }

  public synchronized String decryptMessage(
      long groupId, EncryptedMessageContent content) throws GeneralSecurityException {
    byte[] key = getGroupKey(groupId, content.keyVersion());
    byte[] ciphertextAndTag = concatenate(content.ciphertext(), content.authenticationTag());
    return new String(
        aesGcm(
            false,
            new SecretKeySpec(key, "AES"),
            content.nonce(),
            null,
            ciphertextAndTag),
        StandardCharsets.UTF_8);
  }

  public synchronized RecipientKeyEnvelope createEnvelope(
      byte[] recipientPublicKey,
      long recipientPublicKeyId,
      long groupId,
      int epoch,
      long recipientUserId,
      int recipientKeyVersion,
      byte[] groupKey)
      throws GeneralSecurityException {
    if (recipientPublicKey.length != 32 || groupKey.length != 32) {
      throw new IllegalArgumentException("HPKE key material must contain 32 bytes");
    }
    KeyPair ephemeral = generateX25519KeyPair();
    byte[] encapsulated = rawPublicKey(ephemeral.getPublic());
    PublicKey recipient = decodeRawPublicKey(recipientPublicKey);
    byte[] shared = dhkemSharedSecret(ephemeral.getPrivate(), recipient, encapsulated, recipientPublicKey);
    HpkeContext context = hpkeContext(shared);
    byte[] aad = envelopeAad(groupId, epoch, recipientUserId, recipientKeyVersion);
    byte[] encrypted = aesGcm(true, context.key(), context.nonce(), aad, groupKey);
    return new RecipientKeyEnvelope(
        recipientPublicKeyId,
        EncryptionAlgorithms.KEY_ENVELOPE,
        encapsulated,
        encrypted);
  }

  public synchronized byte[] openEnvelope(
      RecipientKeyEnvelope envelope,
      long groupId,
      int epoch,
      long recipientUserId,
      int recipientKeyVersion)
      throws GeneralSecurityException, IOException {
    ensureIdentity();
    byte[] encapsulated = envelope.encapsulatedKey();
    byte[] recipientPublic = rawPublicKey(identity.getPublic());
    PublicKey senderEphemeral = decodeRawPublicKey(encapsulated);
    byte[] shared =
        dhkemSharedSecret(identity.getPrivate(), senderEphemeral, encapsulated, recipientPublic);
    HpkeContext context = hpkeContext(shared);
    byte[] groupKey =
        aesGcm(
            false,
            context.key(),
            context.nonce(),
            envelopeAad(groupId, epoch, recipientUserId, recipientKeyVersion),
            envelope.encryptedGroupKey());
    if (groupKey.length != 32) {
      throw new GeneralSecurityException("The decrypted group key has an invalid length");
    }
    storeGroupKey(groupId, epoch, groupKey);
    return groupKey;
  }

  private byte[] getGroupKey(long groupId, int version) throws GeneralSecurityException {
    Map<Integer, byte[]> versions = groupKeys.get(groupId);
    byte[] key = versions == null ? null : versions.get(version);
    if (key == null) {
      throw new GeneralSecurityException("No local key is available for this group-key version");
    }
    return key.clone();
  }

  private void ensureIdentity() throws GeneralSecurityException, IOException {
    if (identity == null) {
      identity = generateX25519KeyPair();
      saveVault();
    }
  }

  private void saveVault() throws IOException, GeneralSecurityException {
    ByteArrayOutputStream plainBytes = new ByteArrayOutputStream();
    try (DataOutputStream out = new DataOutputStream(plainBytes)) {
      byte[] privateEncoded = identity == null ? new byte[0] : identity.getPrivate().getEncoded();
      byte[] publicRaw = identity == null ? new byte[0] : rawPublicKey(identity.getPublic());
      writeBytes(out, privateEncoded);
      writeBytes(out, publicRaw);
      out.writeInt(groupKeys.size());
      for (var groupEntry : groupKeys.entrySet()) {
        out.writeLong(groupEntry.getKey());
        out.writeInt(groupEntry.getValue().size());
        for (var keyEntry : groupEntry.getValue().entrySet()) {
          out.writeInt(keyEntry.getKey());
          writeBytes(out, keyEntry.getValue());
        }
      }
    }
    byte[] nonce = randomBytes(NONCE_BYTES);
    byte[] ciphertext = aesGcm(true, vaultKey, nonce, VAULT_MAGIC, plainBytes.toByteArray());
    Path temporary = Files.createTempFile(vaultPath.getParent(), "group-key-", ".tmp");
    try {
      try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(temporary))) {
        out.write(VAULT_MAGIC);
        out.write(salt);
        out.write(nonce);
        writeBytes(out, ciphertext);
      }
      try {
        Files.move(
            temporary,
            vaultPath,
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException exception) {
        Files.move(temporary, vaultPath, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(temporary);
      Arrays.fill(plainBytes.toByteArray(), (byte) 0);
    }
  }

  private void loadVault() throws IOException, GeneralSecurityException {
    byte[] file = Files.readAllBytes(vaultPath);
    if (file.length > MAX_VAULT_BYTES) {
      throw new IOException("The local encryption-key vault is unexpectedly large");
    }
    byte[] plaintext;
    try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(file))) {
      byte[] magic = in.readNBytes(VAULT_MAGIC.length);
      if (!MessageDigest.isEqual(magic, VAULT_MAGIC)) {
        throw new IOException("The local encryption-key vault has an unsupported format");
      }
      byte[] fileSalt = in.readNBytes(SALT_BYTES);
      if (!MessageDigest.isEqual(fileSalt, salt)) {
        throw new IOException("The local encryption-key vault salt is invalid");
      }
      byte[] nonce = in.readNBytes(NONCE_BYTES);
      byte[] ciphertext = readBytes(in);
      if (in.available() != 0) {
        throw new IOException("The local encryption-key vault contains trailing data");
      }
      plaintext = aesGcm(false, vaultKey, nonce, VAULT_MAGIC, ciphertext);
    }
    try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(plaintext))) {
      byte[] privateEncoded = readBytes(in);
      byte[] publicRaw = readBytes(in);
      if (privateEncoded.length > 0 || publicRaw.length > 0) {
        if (privateEncoded.length == 0 || publicRaw.length != 32) {
          throw new IOException("The local encryption-key identity is incomplete");
        }
        PrivateKey privateKey =
            KeyFactory.getInstance("X25519").generatePrivate(new PKCS8EncodedKeySpec(privateEncoded));
        PublicKey publicKey = decodeRawPublicKey(publicRaw);
        identity = new KeyPair(publicKey, privateKey);
      }
      int groupCount = checkedCount(in.readInt());
      for (int i = 0; i < groupCount; i++) {
        long groupId = in.readLong();
        int keyCount = checkedCount(in.readInt());
        Map<Integer, byte[]> versions = new HashMap<>();
        for (int j = 0; j < keyCount; j++) {
          int version = in.readInt();
          byte[] groupKey = readBytes(in);
          if (groupId <= 0 || version <= 0 || groupKey.length != 32) {
            throw new IOException("The local encryption-key vault contains invalid key metadata");
          }
          versions.put(version, groupKey);
        }
        groupKeys.put(groupId, versions);
      }
      if (in.available() != 0) {
        throw new IOException("The local encryption-key vault contains trailing plaintext data");
      }
    } finally {
      Arrays.fill(plaintext, (byte) 0);
      Arrays.fill(file, (byte) 0);
    }
  }

  private static byte[] readSalt(Path path) throws IOException {
    if (!Files.exists(path)) {
      return null;
    }
    try (DataInputStream in = new DataInputStream(Files.newInputStream(path))) {
      byte[] magic = in.readNBytes(VAULT_MAGIC.length);
      if (!MessageDigest.isEqual(magic, VAULT_MAGIC)) {
        throw new IOException("The local encryption-key vault has an unsupported format");
      }
      byte[] value = in.readNBytes(SALT_BYTES);
      if (value.length != SALT_BYTES) {
        throw new IOException("The local encryption-key vault is truncated");
      }
      return value;
    }
  }

  private static SecretKey deriveVaultKey(char[] password, byte[] salt)
      throws GeneralSecurityException {
    PBEKeySpec spec = new PBEKeySpec(password, salt, PBKDF2_ITERATIONS, 256);
    try {
      byte[] encoded =
          SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
      return new SecretKeySpec(encoded, "AES");
    } finally {
      spec.clearPassword();
    }
  }

  private static KeyPair generateX25519KeyPair() throws GeneralSecurityException {
    KeyPairGenerator generator = KeyPairGenerator.getInstance("X25519");
    generator.initialize(NamedParameterSpec.X25519, RANDOM);
    return generator.generateKeyPair();
  }

  private static byte[] rawPublicKey(PublicKey key) {
    BigInteger u = ((XECPublicKey) key).getU();
    byte[] bigEndian = u.toByteArray();
    byte[] littleEndian = new byte[32];
    for (int i = 0; i < Math.min(bigEndian.length, littleEndian.length); i++) {
      littleEndian[i] = bigEndian[bigEndian.length - 1 - i];
    }
    return littleEndian;
  }

  private static PublicKey decodeRawPublicKey(byte[] raw) throws GeneralSecurityException {
    if (raw.length != 32) {
      throw new GeneralSecurityException("X25519 public keys must contain 32 bytes");
    }
    return KeyFactory.getInstance("X25519")
        .generatePublic(new X509EncodedKeySpec(concatenate(PUBLIC_KEY_PREFIX, raw)));
  }

  private static byte[] dhkemSharedSecret(
      PrivateKey privateKey, PublicKey peerPublic, byte[] encapsulated, byte[] recipientPublic)
      throws GeneralSecurityException {
    KeyAgreement agreement = KeyAgreement.getInstance("X25519");
    agreement.init(privateKey);
    agreement.doPhase(peerPublic, true);
    byte[] dh = agreement.generateSecret();
    byte[] kemSuite = concatenate("KEM".getBytes(StandardCharsets.US_ASCII), i2osp(0x20, 2));
    byte[] eaePrk = labeledExtract(new byte[0], kemSuite, "eae_prk", dh);
    byte[] context = concatenate(encapsulated, recipientPublic);
    return labeledExpand(eaePrk, kemSuite, "shared_secret", context, 32);
  }

  private static HpkeContext hpkeContext(byte[] sharedSecret) throws GeneralSecurityException {
    byte[] suite =
        concatenate(
            "HPKE".getBytes(StandardCharsets.US_ASCII),
            i2osp(0x20, 2),
            i2osp(0x01, 2),
            i2osp(0x02, 2));
    byte[] kdfSuite = concatenate("KDF".getBytes(StandardCharsets.US_ASCII), i2osp(0x01, 2));
    byte[] pskIdHash = labeledExtract(new byte[0], kdfSuite, "psk_id_hash", new byte[0]);
    byte[] infoHash =
        labeledExtract(
            new byte[0],
            kdfSuite,
            "info_hash",
            EncryptionAlgorithms.HPKE_INFO.getBytes(StandardCharsets.UTF_8));
    byte[] keyScheduleContext = concatenate(new byte[] {0}, pskIdHash, infoHash);
    byte[] secret = labeledExtract(sharedSecret, suite, "secret", new byte[0]);
    byte[] key = labeledExpand(secret, suite, "key", keyScheduleContext, 32);
    byte[] nonce = labeledExpand(secret, suite, "base_nonce", keyScheduleContext, 12);
    return new HpkeContext(new SecretKeySpec(key, "AES"), nonce);
  }

  private static byte[] labeledExtract(byte[] salt, byte[] suite, String label, byte[] input)
      throws GeneralSecurityException {
    byte[] labeledInput =
        concatenate(
            "HPKE-v1".getBytes(StandardCharsets.US_ASCII),
            suite,
            label.getBytes(StandardCharsets.US_ASCII),
            input);
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(salt.length == 0 ? new byte[32] : salt, "HmacSHA256"));
    return mac.doFinal(labeledInput);
  }

  private static byte[] labeledExpand(
      byte[] prk, byte[] suite, String label, byte[] info, int length)
      throws GeneralSecurityException {
    byte[] labeledInfo =
        concatenate(
            i2osp(length, 2),
            "HPKE-v1".getBytes(StandardCharsets.US_ASCII),
            suite,
            label.getBytes(StandardCharsets.US_ASCII),
            info);
    byte[] output = new byte[length];
    byte[] previous = new byte[0];
    int offset = 0;
    for (int counter = 1; offset < length; counter++) {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(prk, "HmacSHA256"));
      previous = mac.doFinal(concatenate(previous, labeledInfo, new byte[] {(byte) counter}));
      int count = Math.min(previous.length, length - offset);
      System.arraycopy(previous, 0, output, offset, count);
      offset += count;
    }
    return output;
  }

  private static byte[] aesGcm(
      boolean encrypt, SecretKey key, byte[] nonce, byte[] aad, byte[] input)
      throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(
        encrypt ? Cipher.ENCRYPT_MODE : Cipher.DECRYPT_MODE,
        key,
        new GCMParameterSpec(128, nonce));
    if (aad != null) {
      cipher.updateAAD(aad);
    }
    return cipher.doFinal(input);
  }

  private static byte[] envelopeAad(
      long groupId, int epoch, long recipientUserId, int recipientKeyVersion) {
    String value =
        "JavaChatSystem-V1|conversation="
            + Long.toUnsignedString(groupId)
            + "|epoch="
            + Integer.toUnsignedString(epoch)
            + "|recipient-user="
            + Long.toUnsignedString(recipientUserId)
            + "|recipient-key="
            + Integer.toUnsignedString(recipientKeyVersion);
    return value.getBytes(StandardCharsets.UTF_8);
  }

  private static byte[] i2osp(int value, int length) {
    byte[] result = new byte[length];
    for (int index = length - 1; index >= 0; index--) {
      result[index] = (byte) value;
      value >>>= 8;
    }
    return result;
  }

  private static byte[] concatenate(byte[]... values) {
    int length = Arrays.stream(values).mapToInt(value -> value.length).sum();
    byte[] result = new byte[length];
    int offset = 0;
    for (byte[] value : values) {
      System.arraycopy(value, 0, result, offset, value.length);
      offset += value.length;
    }
    return result;
  }

  private static byte[] randomBytes(int length) {
    byte[] bytes = new byte[length];
    RANDOM.nextBytes(bytes);
    return bytes;
  }

  private static void writeBytes(DataOutputStream out, byte[] value) throws IOException {
    out.writeInt(value.length);
    out.write(value);
  }

  private static byte[] readBytes(DataInputStream in) throws IOException {
    int length = in.readInt();
    if (length < 0 || length > MAX_VAULT_BYTES) {
      throw new IOException("The local encryption-key vault contains an invalid length");
    }
    byte[] result = in.readNBytes(length);
    if (result.length != length) {
      throw new IOException("The local encryption-key vault is truncated");
    }
    return result;
  }

  private static int checkedCount(int count) throws IOException {
    if (count < 0 || count > 100_000) {
      throw new IOException("The local encryption-key vault contains an invalid count");
    }
    return count;
  }

  private record HpkeContext(SecretKey key, byte[] nonce) {}
}
