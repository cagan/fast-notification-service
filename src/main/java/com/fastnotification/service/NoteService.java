package com.fastnotification.service;

import com.fastnotification.dto.NoteRequest;
import com.fastnotification.dto.NoteResponse;
import com.fastnotification.mapper.NoteMapper;
import com.fastnotification.model.Note;
import com.fastnotification.repository.NoteRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class NoteService {
    
    private final NoteRepository noteRepository;
    private final NoteMapper noteMapper;
    private final MeterRegistry meterRegistry;

/* <<<<<<<<<<<<<<  ✨ Windsurf Command 🌟 >>>>>>>>>>>>>>>> */
/* <<<<<<<<<<<<<<  ✨ Windsurf Command 🌟 >>>>>>>>>>>>>>>> */

    public NoteResponse createNote(NoteRequest request) {
        log.info("Creating new note for user: {}", request.getUserId());
        Timer timer = Timer.builder("note.create")
                .tag("method", "createNote")
                .register(meterRegistry);
        Timer.Sample sample = Timer.start(meterRegistry);
        Note note = noteMapper.toEntity(request);
        Note savedNote = noteRepository.save(note);
        sample.stop(timer);
        log.info("Created note with id: {}", savedNote.getId());
/* <<<<<<<<<<  e9c8b392-1e0c-488e-a28f-383878911a2c  >>>>>>>>>>> */
        return noteMapper.toResponse(savedNote);
/* <<<<<<<<<<  c9fbcfd1-143e-49ed-83f8-1d2d11e5be1d  >>>>>>>>>>> */
    }
    
    public List<NoteResponse> getUserNotes(String userId) {
        log.info("Fetching all active notes for user: {}", userId);
        Timer timer = Timer.builder("note.get")
                .tag("method", "getUserNotes")
                .register(meterRegistry);
        Timer.Sample sample = Timer.start(meterRegistry);
        List<NoteResponse> notes = noteRepository.findByUserIdAndActiveTrueOrderByReminderTimeAsc(userId)
                .stream()
                .map(noteMapper::toResponse)
                .collect(Collectors.toList());
        sample.stop(timer);
        return notes;
    }
    
    public Optional<NoteResponse> getNoteById(String id) {
        log.info("Fetching note by id: {}", id);
        Timer timer = Timer.builder("note.get")
                .tag("method", "getNoteById")
                .register(meterRegistry);
        Timer.Sample sample = Timer.start(meterRegistry);
        Optional<NoteResponse> note = noteRepository.findByIdAndActiveTrue(id)
                .map(noteMapper::toResponse);
        sample.stop(timer);
        return note;
    }
    
    public Optional<NoteResponse> updateNote(String id, NoteRequest request) {
        log.info("Updating note with id: {}", id);
        Timer timer = Timer.builder("note.update")
                .tag("method", "updateNote")
                .register(meterRegistry);
        Timer.Sample sample = Timer.start(meterRegistry);
        Optional<NoteResponse> result = noteRepository.findByIdAndActiveTrue(id)
                .map(noteEntity -> {
                    noteMapper.updateEntityFromRequest(request, noteEntity);
                    Note updatedNote = noteRepository.save(noteEntity);
                    log.info("Updated note with id: {}", updatedNote.getId());
                    return noteMapper.toResponse(updatedNote);
                });
        sample.stop(timer);
        return result;
    }
    
    public boolean deleteNote(String id) {
        log.info("Deleting note with id: {}", id);
        Timer timer = Timer.builder("note.delete")
                .tag("method", "deleteNote")
                .register(meterRegistry);
        Timer.Sample sample = Timer.start(meterRegistry);
        boolean result = noteRepository.findByIdAndActiveTrue(id)
                           .map(note -> {
                               note.setActive(false);
                               note.setUpdatedAt(LocalDateTime.now());
                               noteRepository.save(note);
                               log.info("Deleted note with ID: {}", id);
                               return true;
                           })
                           .orElse(false);
        sample.stop(timer);
        return result;
    }
    
    List<Note> getNotesReadyForNotification() {
        log.info("Checking for notes ready for notification");
        Timer timer = Timer.builder("note.getReadyForNotification")
                .tag("method", "getNotesReadyForNotification")
                .register(meterRegistry);
        Timer.Sample sample = Timer.start(meterRegistry);
        LocalDateTime now = LocalDateTime.now();
        log.debug("Checking for notes ready for notification at: {}", now);
        List<Note> notes = noteRepository.findByReminderTimeLessThanEqualAndActiveTrueAndNotifiedFalse(now);
        sample.stop(timer);
        return notes;
    }
    
    Page<Note> getNotesReadyForNotificationPaginated(int page, int size) {
        LocalDateTime now = LocalDateTime.now();
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "reminderTime"));
        return noteRepository.findNotesReadyForNotificationPaginated(now, pageable);
    }
    
    @Transactional(readOnly = true)
    public long countNotesReadyForNotification(LocalDateTime currentTime) {
        Timer.Sample timer = Timer.start(meterRegistry);
        try {
            return noteRepository.countByReminderTimeLessThanEqualAndActiveTrueAndNotifiedFalse(currentTime);
        } finally {
            timer.stop(meterRegistry.timer("note.count.ready.for.notification.time"));
        }
    }
    
    public void markAsNotified(String noteId) {
        log.info("Marking note as notified: {}", noteId);
        Timer timer = Timer.builder("note.markAsNotified")
                .tag("method", "markAsNotified")
                .register(meterRegistry);
        Timer.Sample sample = Timer.start(meterRegistry);
        noteRepository.findById(noteId)
                     .ifPresent(note -> {
                         note.setNotified(true);
                         note.setUpdatedAt(LocalDateTime.now());
                         noteRepository.save(note);
                         log.info("Marked note as notified: {}", noteId);
                     });
        sample.stop(timer);
    }
    
    public long countNotesReadyForNotification() {
        Timer timer = Timer.builder("note.countReadyForNotification")
                .tag("method", "countNotesReadyForNotification")
                .register(meterRegistry);
        Timer.Sample sample = Timer.start(meterRegistry);
        
        LocalDateTime now = LocalDateTime.now();
        long count = noteRepository.countByReminderTimeLessThanEqualAndActiveTrueAndNotifiedFalse(now);
        
        // Record metrics
        meterRegistry.counter("database.query.notes.count").increment();
        meterRegistry.gauge("notification.pending.total", count);
        
        sample.stop(timer);
        return count;
    }
}
