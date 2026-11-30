package com.chat.user.model;

import java.util.Objects;

public record FriendEntry(UserProfile profile, boolean online, long userId) {
  public FriendEntry {
    Objects.requireNonNull(profile, "profile");
  }

  public FriendEntry(UserProfile profile, boolean online) {
    this(profile, online, 0L);
  }

  public FriendEntry withOnline(boolean nextOnline) {
    return new FriendEntry(profile, nextOnline, userId);
  }

  public String username() {
    return profile.username();
  }

  public String fullName() {
    return profile.fullName();
  }
}
