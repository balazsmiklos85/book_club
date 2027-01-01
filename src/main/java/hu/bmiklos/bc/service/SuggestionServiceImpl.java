package hu.bmiklos.bc.service;

import hu.bmiklos.bc.business.security.ActiveUserService;
import hu.bmiklos.bc.business.security.AuthenticatedService;
import hu.bmiklos.bc.controller.dto.CreateBookRequest;
import hu.bmiklos.bc.controller.dto.SuggestionFormData;
import hu.bmiklos.bc.model.Book;
import hu.bmiklos.bc.model.Suggestion;
import hu.bmiklos.bc.model.User;
import hu.bmiklos.bc.repository.BookRepository;
import hu.bmiklos.bc.repository.SuggestionRepository;
import hu.bmiklos.bc.service.dto.BookAndSuggesterDto;
import hu.bmiklos.bc.service.dto.SuggestionDto;
import hu.bmiklos.bc.service.mapper.BookToBookAndSuggesterDtoConverter;
import hu.bmiklos.bc.service.mapper.SuggestionMapper;
import jakarta.persistence.EntityNotFoundException;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

@Service
public class SuggestionServiceImpl extends AuthenticatedService implements SuggestionService {

  private final ActiveUserService activeUserService;
  private final BookService bookService;
  private final BookRepository bookRepository;
  private final SuggestionRepository suggestionRepository;

  public SuggestionServiceImpl(
      ActiveUserService activeUserService,
      BookService bookService,
      BookRepository bookRepository,
      SuggestionRepository suggestionRepository) {
    this.activeUserService = activeUserService;
    this.bookService = bookService;
    this.bookRepository = bookRepository;
    this.suggestionRepository = suggestionRepository;
  }

  @Override
  public void createSuggestion(CreateBookRequest book) {
    var createdBook = bookService.createBook(book);
    var suggestion =
        new Suggestion(createdBook.getId(), getUserId(), Instant.now(), book.getDescription());
    suggestionRepository.saveAndFlush(suggestion);
  }

  @Override
  @Nullable
  public SuggestionDto getSuggestion(UUID id) {
    Optional<Suggestion> suggestion = suggestionRepository.findById(id);
    if (suggestion.isPresent()) {
      return SuggestionMapper.mapToDto(suggestion.get());
    }
    Optional<Book> book = bookRepository.findById(id);
    return book.map(SuggestionMapper::mapToDto)
        .map(BookAndSuggesterDto::suggestions)
        .map(Collection::stream)
        .map(Stream::findFirst)
        .map(Optional::get)
        .orElse(null);
  }

  @Override
  public BookAndSuggesterDto getBookBySuggestionId(UUID id) {
    Optional<Suggestion> suggestion = suggestionRepository.findById(id);

    if (suggestion.isPresent()) {
      return suggestion
          .map(Suggestion::getBook)
          .map(new BookToBookAndSuggesterDtoConverter()::convert)
          .orElseThrow(() -> new EntityNotFoundException("Book not found."));
    }

    Optional<Book> book = bookRepository.findById(id);
    if (book.isPresent()) {
      return new BookToBookAndSuggesterDtoConverter().convert(book.get());
    }
    throw new EntityNotFoundException("Suggestion or book not found.");
  }

  @Override
  public void updateSuggestion(UUID id, SuggestionFormData suggestionData) {
    Optional<Suggestion> storedSuggestion = suggestionRepository.findById(id);
    if (storedSuggestion.isPresent()) {
      Suggestion suggestion = storedSuggestion.get();
      suggestion.setDescription(suggestionData.getDescription());
      suggestionRepository.saveAndFlush(suggestion);
      Book book = suggestion.getBook();
      if (book == null && suggestion.getBookId() != null) {
        book = bookRepository.findById(suggestion.getBookId()).orElse(null);
      }
      if (book != null) {
        updateBookDetails(book, suggestionData);
        bookRepository.save(book);
      }
    } else {
      UUID bookId = UUID.fromString(suggestionData.getBookId());
      Optional<Book> storedBook = bookRepository.findById(bookId);
      if (storedBook.isPresent()) {
        Book book = storedBook.get();
        User bookRecommender = book.getRecommender();
        UUID recommenderId = bookRecommender != null ? bookRecommender.getId() : null;
        if (activeUserService.isAdmin()
            || activeUserService.isCurrentUser(recommenderId)
            || activeUserService.isCurrentUser(book.getRecommenderExternalId())) {
          UUID suggesterId = recommenderId != null ? recommenderId : getUserId();
          var suggestion =
              new Suggestion(
                  bookId, suggesterId, book.getRecommendedAt(), suggestionData.getDescription());
          suggestionRepository.saveAndFlush(suggestion);
          updateBookDetails(book, suggestionData);
          book.setRecommender(null);
          book.setRecommendedAt(null);
          book.setRecommenderExternalId(null);
          bookRepository.save(book);
        } else {
          throw new IllegalArgumentException(
              "You can only edit your own suggestions."); // TODO this should be controller
          // responsibility!
        }
      } else {
        throw new EntityNotFoundException("Previous suggestion not found.");
      }
    }
  }

  private void updateBookDetails(Book book, SuggestionFormData suggestionData) {
    if (suggestionData.getAuthor() != null) {
      book.setAuthor(suggestionData.getAuthor());
    }
    if (suggestionData.getTitle() != null) {
      book.setTitle(suggestionData.getTitle());
    }
    if (suggestionData.getUrl() != null) {
      book.setUrl(suggestionData.getUrl());
    }
  }

  @Override
  public void removeForBook(UUID bookId) {
    suggestionRepository.deleteByBookId(bookId);

    Optional<Book> book = bookRepository.findById(bookId);
    if (book.isPresent()) {
      Book persistedBook = book.get();
      persistedBook.setRecommenderExternalId(null);
      persistedBook.setRecommendedAt(null);
      bookRepository.save(persistedBook);
    }
  }
}
