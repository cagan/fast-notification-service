package com.fastnotification.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NoteResponse {
    private String id;
    private String userId;
    private String title;
    private String content;
    private LocalDateTime reminderTime;
    private boolean isActive;
    private boolean isNotified;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
