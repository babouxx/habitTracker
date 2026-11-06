package com.baboux.perso.habittracker.category;

import com.baboux.perso.habittracker.common.InvalidInputException;
import com.baboux.perso.habittracker.common.NotFoundException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
    private final JdbcTemplate jdbc;

    public CategoryService(CategoryRepository categoryRepository, TagRepository tagRepository, JdbcTemplate jdbc) {
        this.categoryRepository = categoryRepository;
        this.tagRepository = tagRepository;
        this.jdbc = jdbc;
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

    /**
     * Retrouve les tags de l'utilisateur par nom, sans tenir compte de la casse, et crée les absents avec une couleur de la palette.
     * Un tag existant garde son écriture ; un tag nouveau garde celle de la saisie.
     */
    @Transactional
    public Set<Tag> findOrCreateTags(Long userId, List<String> names) {
        Map<String, Tag> known = new HashMap<>();
        List<Tag> existing = tagRepository.findByUserIdOrderByName(userId);
        existing.forEach(tag -> known.put(tag.getName().toLowerCase(Locale.ROOT), tag));
        Set<Tag> result = new LinkedHashSet<>();
        int created = 0;
        for (String name : names) {
            Tag tag = known.get(name.toLowerCase(Locale.ROOT));
            if (tag == null) {
                tag = tagRepository.save(new Tag(userId, name, TagPalette.colorAt(existing.size() + created++)));
                known.put(name.toLowerCase(Locale.ROOT), tag);
            }
            result.add(tag);
        }
        return result;
    }

    /** Pour le chargement par lot : les ids viennent de lignes déjà filtrées par utilisateur. */
    @Transactional(readOnly = true)
    public Map<Long, CategoryView> byIds(Collection<Long> ids) {
        return categoryRepository.findAllById(ids).stream()
                .map(CategoryView::of)
                .collect(Collectors.toMap(CategoryView::id, Function.identity()));
    }

    /** Les tâches et habitudes de la catégorie sont détachées par la clé étrangère (ON DELETE SET NULL). */
    @Transactional
    public void deleteCategory(Long userId, Long id) {
        categoryRepository.delete(categoryRepository.findByIdAndUserId(id, userId).orElseThrow(NotFoundException::new));
    }

    /** Le tag est retiré de ses tâches par la clé étrangère de task_tag (ON DELETE CASCADE). */
    @Transactional
    public void deleteTag(Long userId, Long id) {
        tagRepository.delete(tagRepository.findByIdAndUserId(id, userId).orElseThrow(NotFoundException::new));
    }

    /** Tâches non supprimées et habitudes, archivées comprises ; les ids absents du résultat valent 0. */
    @Transactional(readOnly = true)
    public Map<Long, Integer> categoryUsage(Collection<Long> ids) {
        return counts("""
                SELECT category_id AS id, count(*) AS n FROM (
                    SELECT category_id FROM task WHERE archived_at IS NULL
                    UNION ALL
                    SELECT category_id FROM habit
                ) used WHERE category_id IN (:ids) GROUP BY category_id""", ids);
    }

    @Transactional(readOnly = true)
    public Map<Long, Integer> tagUsage(Collection<Long> ids) {
        return counts("""
                SELECT tt.tag_id AS id, count(*) AS n FROM task_tag tt
                JOIN task t ON t.id = tt.task_id AND t.archived_at IS NULL
                WHERE tt.tag_id IN (:ids) GROUP BY tt.tag_id""", ids);
    }

    private Map<Long, Integer> counts(String sql, Collection<Long> ids) {
        Map<Long, Integer> result = new HashMap<>();
        ids.forEach(id -> result.put(id, 0));
        new NamedParameterJdbcTemplate(jdbc).query(sql, Map.of("ids", ids),
                rs -> { result.put(rs.getLong("id"), rs.getInt("n")); });
        return result;
    }
}
