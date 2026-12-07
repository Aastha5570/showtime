package com.example.projectjava.note;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notes")
public class NoteController {
	private final NoteRepository noteRepository;

	public NoteController(NoteRepository noteRepository) {
		this.noteRepository = noteRepository;
	}

	@GetMapping
	public List<Note> getNotes() {
		return noteRepository.findAll();
	}

	@PostMapping
	public ResponseEntity<Note> createNote(@Valid @RequestBody CreateNoteRequest request) {
		Note note = noteRepository.save(new Note(request.title()));
		return ResponseEntity.created(URI.create("/api/notes/" + note.getId())).body(note);
	}

	private record CreateNoteRequest(@NotBlank @Size(max = 120) String title) {
	}
}