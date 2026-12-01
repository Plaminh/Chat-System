package com.chat.user.model;

import java.time.LocalDate;
import java.util.Objects;

public final class UserSessionState {
  private UserProfile profile;
  private long userId;
  private char[] encryptionPassword;
  private boolean signedIn;

  public UserSessionState(UserProfile profile) {
    this.profile = Objects.requireNonNull(profile, "profile");
  }

  public static UserSessionState createSample() {
    return new UserSessionState(
        new UserProfile(
            "alex.morgan",
            "Alex Morgan",
            "alex@example.test",
            "Sample address",
            LocalDate.of(2000, 1, 1),
            "Not specified"));
  }

  public UserProfile getProfile() {
    return profile;
  }

  public boolean isSignedIn() {
    return signedIn;
  }

  public void signIn() {
    signedIn = true;
  }

  public void signInAs(String username, String fullName, String email) {
    signInAs(0, username, fullName, email);
  }

  public void signInAs(long userId, String username, String fullName, String email) {
    this.userId = userId;
    profile =
        new UserProfile(
            username,
            fullName,
            email,
            profile.address(),
            profile.dateOfBirth(),
            profile.gender(),
            userId);
    signedIn = true;
  }

  public long getUserId() {
    return userId;
  }

  public void setEncryptionPassword(char[] password) {
    clearEncryptionPassword();
    encryptionPassword = password.clone();
  }

  public char[] takeEncryptionPassword() {
    if (encryptionPassword == null) {
      return new char[0];
    }
    char[] password = encryptionPassword;
    encryptionPassword = null;
    return password;
  }

  public void signOut() {
    signedIn = false;
    userId = 0;
    clearEncryptionPassword();
  }

  public void updateProfile(UserProfile profile) {
    UserProfile updated = Objects.requireNonNull(profile, "profile");
    this.profile =
        updated.userId() > 0 || userId <= 0
            ? updated
            : new UserProfile(
                updated.username(),
                updated.fullName(),
                updated.email(),
                updated.address(),
                updated.dateOfBirth(),
                updated.gender(),
                userId);
  }

  private void clearEncryptionPassword() {
    if (encryptionPassword != null) {
      java.util.Arrays.fill(encryptionPassword, '\0');
      encryptionPassword = null;
    }
  }
}
