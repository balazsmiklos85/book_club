package hu.bmiklos.bc.controller;

import hu.bmiklos.bc.business.security.ActiveUserService;
import hu.bmiklos.bc.controller.dto.CreateBookRequest;
import hu.bmiklos.bc.controller.dto.SuggestionFormData;
import hu.bmiklos.bc.service.SuggestionService;
import hu.bmiklos.bc.service.dto.BookAndSuggesterDto;
import hu.bmiklos.bc.service.dto.SuggestionDto;
import hu.bmiklos.bc.service.dto.UserDto;
import hu.bmiklos.bc.service.mapper.SuggestionDtoToSuggestionFormDataConverter;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

/**
 * @deprecated Methods should be moved eventually to SuggestionController in adapter-web-thymeleaf
 */
@Controller
@RequestMapping("/suggestion")
@Deprecated
public class DeprecatedSuggestionController {
  private final ActiveUserService activeUserService;
  private final SuggestionService suggestionService;

  public DeprecatedSuggestionController(
      ActiveUserService activeUserService, SuggestionService suggestionService) {
    this.activeUserService = activeUserService;
    this.suggestionService = suggestionService;
  }

  @GetMapping("/new")
  public ModelAndView newBookForm() {
    return new ModelAndView("suggestion/new", "book", new CreateBookRequest());
  }

  @GetMapping("/{id}")
  public ModelAndView getSuggestion(@PathVariable UUID id) {
    BookAndSuggesterDto bookAndSuggestion = suggestionService.getBookBySuggestionId(id);
    Optional<SuggestionDto> suggestion = getSuggestion(bookAndSuggestion, id);
    if (suggestion.isEmpty()) {
      throw new IllegalArgumentException("No suggestion found with ID " + id);
    }
    SuggestionFormData suggestionData =
        new SuggestionDtoToSuggestionFormDataConverter(id).convert(bookAndSuggestion);
    UUID suggesterId = suggestion.map(SuggestionDto::getSuggester).map(UserDto::getId).orElse(null);
    String viewName =
        "suggestion/"
            + (activeUserService.isCurrentUser(suggesterId) || activeUserService.isAdmin()
                ? "edit"
                : "show");
    return new ModelAndView(viewName, "suggestion", suggestionData);
  }

  @PostMapping("/{id}")
  public ModelAndView updateSuggestion(
      @PathVariable UUID id, @ModelAttribute SuggestionFormData suggestionData) {
    SuggestionDto suggestion = suggestionService.getSuggestion(id);
    if (suggestion == null) {
      throw new IllegalArgumentException("No suggestion found with ID " + id);
    }

    UUID suggesterId = suggestion.getSuggester() != null ? suggestion.getSuggester().getId() : null;
    if (!activeUserService.isAdmin() && !activeUserService.isCurrentUser(suggesterId)) {
      throw new IllegalArgumentException("You can only edit your own suggestions.");
    }

    suggestionService.updateSuggestion(id, suggestionData);
    return new ModelAndView("redirect:/");
  }

  @PostMapping
  public ModelAndView createBook(@ModelAttribute CreateBookRequest book) {
    suggestionService.createSuggestion(book);
    return new ModelAndView("redirect:/");
  }

  private Optional<SuggestionDto> getSuggestion(BookAndSuggesterDto bookAndSuggestion, UUID id) {
    return bookAndSuggestion.suggestions().stream()
        .filter(
            suggestion ->
                id.equals(suggestion.getId())
                    || suggestion.getId() == null && id.equals(bookAndSuggestion.book().getId()))
        .findFirst();
  }
}
