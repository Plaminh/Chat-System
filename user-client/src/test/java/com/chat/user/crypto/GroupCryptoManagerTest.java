package com.chat.user.crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.chat.common.dto.encryption.EncryptedMessageContent;
import com.chat.common.dto.encryption.RecipientKeyEnvelope;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GroupCryptoManagerTest {
  @TempDir Path tempDirectory;

  private String previousUserHome;

  @BeforeEach
  void setUp() {
    previousUserHome = System.getProperty("user.home");
    System.setProperty("user.home", tempDirectory.toString());
  }

  @AfterEach
  void tearDown() {
    if (previousUserHome == null) {
      System.clearProperty("user.home");
    } else {
      System.setProperty("user.home", previousUserHome);
    }
  }

  @Test
  void hpkeEnvelopeAndEncryptedMessageRoundTripBetweenClients() throws Exception {
    GroupCryptoManager sender = new GroupCryptoManager(101, "sender password".toCharArray());
    GroupCryptoManager recipient =
        new GroupCryptoManager(202, "recipient password".toCharArray());
    byte[] groupKey = new byte[32];
    new SecureRandom().nextBytes(groupKey);

    RecipientKeyEnvelope envelope =
        sender.createEnvelope(
            recipient.publicKey(), 303, 404, 5, 202, 1, groupKey);
    byte[] receivedKey = recipient.openEnvelope(envelope, 404, 5, 202, 1);
    EncryptedMessageContent encrypted =
        recipient.encryptMessage(404, 5, "encrypted group message");

    assertArrayEquals(groupKey, receivedKey);
    assertEquals("encrypted group message", recipient.decryptMessage(404, encrypted));
  }

  @Test
  void protectedVaultPreservesIdentityAndGroupKeysAcrossRestart() throws Exception {
    GroupCryptoManager first = new GroupCryptoManager(505, "local login password".toCharArray());
    byte[] publicKey = first.publicKey();
    byte[] groupKey = new byte[32];
    new SecureRandom().nextBytes(groupKey);
    first.storeGroupKey(606, 2, groupKey);

    GroupCryptoManager reopened =
        new GroupCryptoManager(505, "local login password".toCharArray());
    EncryptedMessageContent encrypted = reopened.encryptMessage(606, 2, "persisted key works");

    assertArrayEquals(publicKey, reopened.publicKey());
    assertEquals("persisted key works", reopened.decryptMessage(606, encrypted));
  }

  @Test
  void changingVaultPasswordPreservesKeysAndAllowsRestartWithNewPassword() throws Exception {
    GroupCryptoManager manager =
        new GroupCryptoManager(707, "old login password".toCharArray());
    byte[] publicKey = manager.publicKey();
    byte[] groupKey = new byte[32];
    new SecureRandom().nextBytes(groupKey);
    manager.storeGroupKey(808, 3, groupKey);

    manager.changeVaultPassword("new login password".toCharArray());
    GroupCryptoManager reopened =
        new GroupCryptoManager(707, "new login password".toCharArray());
    EncryptedMessageContent encrypted = reopened.encryptMessage(808, 3, "still readable");

    assertArrayEquals(publicKey, reopened.publicKey());
    assertEquals("still readable", reopened.decryptMessage(808, encrypted));
    assertThrows(
        GeneralSecurityException.class,
        () -> new GroupCryptoManager(707, "old login password".toCharArray()));
  }
}
