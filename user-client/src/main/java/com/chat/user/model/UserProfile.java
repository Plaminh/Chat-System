package com.chat.user.model;

import java.time.LocalDate;
import java.util.Objects;

public record UserProfile(
    String username,
    String fullName,
    String email,
    String address,
    LocalDate dateOfBirth,
    String gender,
    long userId) {
  public UserProfile(
      String username,
      String fullName,
      String email,
      String address,
      LocalDate dateOfBirth,
      String gender) {
    this(username, fullName, email, address, dateOfBirth, gender, 0);
  }

  public UserProfile {
    Objects.requireNonNull(username, "username");
    Objects.requireNonNull(fullName, "fullName");
    Objects.requireNonNull(email, "email");
    Objects.requireNonNull(address, "address");
    Objects.requireNonNull(dateOfBirth, "dateOfBirth");
    Objects.requireNonNull(gender, "gender");
  }
}
