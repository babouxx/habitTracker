package com.baboux.perso.habittracker.category;

import com.baboux.perso.habittracker.common.InvalidInputException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CategoryService {

    public record CategoryView(Long id, String name, String color) {
        static CategoryView of(Category category) {
            return new CategoryView(category.getId(), category.getName(), category.getColor());
        }
    }

    public record TagView(Long id, String name, String color) {
        public static TagView of(Tag tag) {
            return new TagView(tag.getId(), tag.getName(), tag.getColor());
        }
    }

    public record CreateCategoryInput(@NotBlank @Size(max = 100) String name,
                                      @NotBlank @Pattern(regexp = "#[0-9a-fA-F]{6}") String color) {
    }

    public record CreateTagInput(@NotBlank @Size(max = 100) String name,
                                 @NotBlank @Pattern(regexp = "#[0-9a-fA-F]{6}") String color) {
    }

    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;

    public CategoryService(CategoryRepository categoryRepository, TagRepository tagRepository) {
        this.categoryRepository = categoryRepository;
        this.tagRepository = tagRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryView> categories(Long userId) {
        return categoryRepository.findByUserIdOrderByName(userId).stream().map(CategoryView::of).toList();
    }

    @Transactional(readOnly = true)
    public List<TagView> tags(Long userId) {
        return tagRepository.findByUserIdOrderByName(userId).stream().map(TagView::of).toList();
    }

    /** L'unicité est garantie par la contrainte SQL, pas par un test préalable qui laisserait passer deux requêtes concurrentes. */
    public CategoryView createCategory(Long userId, CreateCategoryInput input) {
        try {
            return CategoryView.of(categoryRepository.saveAndFlush(new Category(userId, input.name(), input.color())));
        } catch (DataIntegrityViolationException e) {
            throw new InvalidInputException("Une catégorie porte déjà ce nom");
        }
    }

    public TagView createTag(Long userId, CreateTagInput input) {
        try {
            return TagView.of(tagRepository.saveAndFlush(new Tag(userId, input.name(), input.color())));
        } catch (DataIntegrityViolationException e) {
            throw new InvalidInputException("Un tag porte déjà ce nom");
        }
    }

    /** Pour le chargement par lot : les ids viennent de lignes déjà filtrées par utilisateur. */
    @Transactional(readOnly = true)
    public Map<Long, CategoryView> byIds(Collection<Long> ids) {
        return categoryRepository.findAllById(ids).stream()
                .map(CategoryView::of)
                .collect(Collectors.toMap(CategoryView::id, Function.identity()));
    }
}
