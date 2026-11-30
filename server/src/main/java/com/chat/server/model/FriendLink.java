package com.chat.server.model;

import java.time.OffsetDateTime;

/** One direct friend of a user and when the friendship was created. */
public record FriendLink(UserBrief friend, OffsetDateTime friendshipCreatedAt) {}
