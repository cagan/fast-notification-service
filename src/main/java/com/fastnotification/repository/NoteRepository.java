package com.fastnotification.repository;

import com.fastnotification.model.Note;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface NoteRepository extends MongoRepository<Note, String> {
    
    List<Note> findByUserIdAndActiveTrue(String userId);
    
    List<Note> findByUserIdAndActiveTrueOrderByReminderTimeAsc(String userId);
    
    @Query("{ 'reminderTime': { $lte: ?0 }, 'active': true, 'notified': false }")
    List<Note> findNotesReadyForNotification(LocalDateTime currentTime);
    
    List<Note> findByReminderTimeLessThanEqualAndActiveTrueAndNotifiedFalse(LocalDateTime currentTime);
    
    @Query("{'active': true, 'notified': false }")
    Page<Note> findNotesReadyForNotificationPaginated(LocalDateTime currentTime, Pageable pageable);
    
    Optional<Note> findByIdAndActiveTrue(String id);
    
    @Query("{ 'userId': ?0, 'reminderTime': { $gte: ?1, $lte: ?2 } }")
    List<Note> findNotesByUserIdAndReminderTimeBetween(String userId, LocalDateTime start, LocalDateTime end);
    
    long countByNotifiedTrue();
    
    long countByReminderTimeLessThanEqualAndActiveTrueAndNotifiedFalse(LocalDateTime currentTime);
}
