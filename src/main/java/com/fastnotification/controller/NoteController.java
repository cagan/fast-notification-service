package com.fastnotification.controller;

import com.fastnotification.dto.NoteRequest;
import com.fastnotification.dto.NoteResponse;
import com.fastnotification.service.NoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/notes")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
@Tag(name = "Note API", description = "API for managing notes")
public class NoteController {
    
    private final NoteService noteService;
    
    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create a new note", description = "Creates a new note with the provided details")
    @ApiResponse(responseCode = "201", description = "Note created successfully", 
                 content = @Content(schema = @Schema(implementation = NoteResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid input")
    public ResponseEntity<NoteResponse> createNote(
            @Parameter(description = "Note details to create", required = true)
            @Valid @RequestBody NoteRequest request) {
        NoteResponse response = noteService.createNote(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    @GetMapping(value = "/user/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get all notes for a user", description = "Returns all active notes for the specified user")
    @ApiResponse(responseCode = "200", description = "Successfully retrieved notes",
                 content = @Content(schema = @Schema(implementation = NoteResponse.class, type = "array")))
    public ResponseEntity<List<NoteResponse>> getUserNotes(
            @Parameter(description = "ID of the user to retrieve notes for", required = true, example = "user123")
            @PathVariable String userId) {
        List<NoteResponse> notes = noteService.getUserNotes(userId);
        return ResponseEntity.ok(notes);
    }
    
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get a note by ID", description = "Returns a single note by its ID")
    @ApiResponse(responseCode = "200", description = "Note found",
                 content = @Content(schema = @Schema(implementation = NoteResponse.class)))
    @ApiResponse(responseCode = "404", description = "Note not found")
    public ResponseEntity<NoteResponse> getNoteById(
            @Parameter(description = "ID of the note to retrieve", required = true, example = "507f1f77bcf86cd799439011")
            @PathVariable String id) {
        return noteService.getNoteById(id)
                         .map(note -> ResponseEntity.ok(note))
                         .orElse(ResponseEntity.notFound().build());
    }
    
    @PutMapping(value = "/{id}", 
               produces = MediaType.APPLICATION_JSON_VALUE, 
               consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update a note", description = "Updates an existing note with the provided details")
    @ApiResponse(responseCode = "200", description = "Note updated successfully",
                 content = @Content(schema = @Schema(implementation = NoteResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid input")
    @ApiResponse(responseCode = "404", description = "Note not found")
    public ResponseEntity<NoteResponse> updateNote(
            @Parameter(description = "ID of the note to update", required = true, example = "507f1f77bcf86cd799439011")
            @PathVariable String id, 
            @Parameter(description = "Updated note details", required = true)
            @Valid @RequestBody NoteRequest request) {
        return noteService.updateNote(id, request)
                         .map(note -> ResponseEntity.ok(note))
                         .orElse(ResponseEntity.notFound().build());
    }
    
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a note", description = "Marks a note as inactive (soft delete)")
    @ApiResponse(responseCode = "204", description = "Note deleted successfully")
    @ApiResponse(responseCode = "404", description = "Note not found")
    public ResponseEntity<Void> deleteNote(
            @Parameter(description = "ID of the note to delete", required = true, example = "507f1f77bcf86cd799439011")
            @PathVariable String id) {
        boolean deleted = noteService.deleteNote(id);
        return deleted ? ResponseEntity.noContent().build() 
                      : ResponseEntity.notFound().build();
    }
}
