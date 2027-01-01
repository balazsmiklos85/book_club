package hu.bmiklos.bc.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hu.bmiklos.bc.business.security.ActiveUserService;
import hu.bmiklos.bc.controller.dto.SuggestionFormData;
import hu.bmiklos.bc.model.Book;
import hu.bmiklos.bc.model.Suggestion;
import hu.bmiklos.bc.model.User;
import hu.bmiklos.bc.repository.BookRepository;
import hu.bmiklos.bc.repository.SuggestionRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class SuggestionServiceTest {
  @Mock private ActiveUserService activeUserService;

  @Mock private BookRepository bookRepository;

  @Mock private SuggestionRepository suggestionRepository;

  @InjectMocks private SuggestionServiceImpl suggestionService;

  @Test
  void removesSuggesionsForBook() {
    var bookId = UUID.randomUUID();

    suggestionService.removeForBook(bookId);

    verify(suggestionRepository, times(1)).deleteByBookId(bookId);
  }

  @Test
  void removesRecommendationForBook() {
    var bookId = UUID.randomUUID();
    var book = new Book();
    book.setId(bookId);
    book.setRecommenderExternalId(-1);
    book.setRecommendedAt(Instant.now());
    when(bookRepository.findById(bookId)).thenReturn(Optional.of(book));

    suggestionService.removeForBook(bookId);

    assertNull(
        book.getRecommenderExternalId(),
        "The historic suggester should have been removed from the book.");
    assertNull(
        book.getRecommendedAt(),
        "The time of the historic suggestion should have been removed from the book.");
  }

  @Test
  void updateSuggestionUpdatesBookDetailsAndDescription() {
    var bookId = UUID.randomUUID();
    var book = new Book("Old Author", "Old Title", "https://example.com/old");
    book.setId(bookId);
    var suggestion = new Suggestion(bookId, UUID.randomUUID(), Instant.now(), "Old description");
    var formData =
        new SuggestionFormData(
            bookId.toString(),
            suggestion.getId().toString(),
            "New Author",
            "New Title",
            "https://example.com/new",
            "New description");
    when(suggestionRepository.findById(suggestion.getId())).thenReturn(Optional.of(suggestion));
    when(bookRepository.findById(bookId)).thenReturn(Optional.of(book));

    suggestionService.updateSuggestion(suggestion.getId(), formData);

    assertEquals("New description", suggestion.getDescription());
    assertEquals("New Author", book.getAuthor());
    assertEquals("New Title", book.getTitle());
    assertEquals("https://example.com/new", book.getUrl());
    verify(suggestionRepository).saveAndFlush(suggestion);
    verify(bookRepository).save(book);
  }

  @Test
  void updateSuggestionPreservesBookDetailsWhenFieldsAreNull() {
    var bookId = UUID.randomUUID();
    var book = new Book("Old Author", "Old Title", "https://example.com/old");
    book.setId(bookId);
    var suggestion = new Suggestion(bookId, UUID.randomUUID(), Instant.now(), "Old description");
    var formData =
        new SuggestionFormData(
            bookId.toString(), suggestion.getId().toString(), null, null, null, "New description");
    when(suggestionRepository.findById(suggestion.getId())).thenReturn(Optional.of(suggestion));
    when(bookRepository.findById(bookId)).thenReturn(Optional.of(book));

    suggestionService.updateSuggestion(suggestion.getId(), formData);

    assertEquals("New description", suggestion.getDescription());
    assertEquals("Old Author", book.getAuthor());
    assertEquals("Old Title", book.getTitle());
    assertEquals("https://example.com/old", book.getUrl());
  }

  @Test
  void updateSuggestionAllowsAdminToEditLegacySuggestionAndPreservesRecommender() {
    var bookId = UUID.randomUUID();
    var recommenderId = UUID.randomUUID();
    var recommender = new User();
    recommender.setId(recommenderId);
    var book = new Book("Old Author", "Old Title", "https://example.com/old", 42, Instant.now());
    book.setId(bookId);
    book.setRecommender(recommender);
    var formData =
        new SuggestionFormData(
            bookId.toString(),
            null,
            "New Author",
            "New Title",
            "https://example.com/new",
            "Updated description");
    when(suggestionRepository.findById(bookId)).thenReturn(Optional.empty());
    when(bookRepository.findById(bookId)).thenReturn(Optional.of(book));
    when(activeUserService.isAdmin()).thenReturn(true);

    suggestionService.updateSuggestion(bookId, formData);

    var captor = ArgumentCaptor.forClass(Suggestion.class);
    verify(suggestionRepository).saveAndFlush(captor.capture());
    assertEquals(recommenderId, captor.getValue().getUserId());
    assertEquals("Updated description", captor.getValue().getDescription());
    assertEquals("New Author", book.getAuthor());
    assertEquals("New Title", book.getTitle());
    assertEquals("https://example.com/new", book.getUrl());
    assertNull(book.getRecommender());
    assertNull(book.getRecommendedAt());
    assertNull(book.getRecommenderExternalId());
    verify(bookRepository).save(book);
  }

  @Test
  void updateSuggestionRejectsNonAdminEditingOtherUsersLegacySuggestion() {
    var bookId = UUID.randomUUID();
    var recommenderId = UUID.randomUUID();
    var recommender = new User();
    recommender.setId(recommenderId);
    var book = new Book("Old Author", "Old Title", "https://example.com/old", 42, Instant.now());
    book.setId(bookId);
    book.setRecommender(recommender);
    var formData =
        new SuggestionFormData(
            bookId.toString(),
            null,
            "New Author",
            "New Title",
            "https://example.com/new",
            "Updated description");
    when(suggestionRepository.findById(bookId)).thenReturn(Optional.empty());
    when(bookRepository.findById(bookId)).thenReturn(Optional.of(book));
    when(activeUserService.isAdmin()).thenReturn(false);
    when(activeUserService.isCurrentUser(recommenderId)).thenReturn(false);
    when(activeUserService.isCurrentUser(42)).thenReturn(false);

    assertThrows(
        IllegalArgumentException.class, () -> suggestionService.updateSuggestion(bookId, formData));

    verify(suggestionRepository, never()).saveAndFlush(any());
    verify(bookRepository, never()).save(any());
  }
}
