package com.baboux.perso.habittracker.controller;

import com.baboux.perso.habittracker.category.CategoryService;
import com.baboux.perso.habittracker.category.CategoryService.CategoryView;
import com.baboux.perso.habittracker.category.CategoryService.TagView;
import com.baboux.perso.habittracker.task.GlobalId;
import com.baboux.perso.habittracker.user.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
class CategoryGraphQlController {

    private final CategoryService categories;

    @QueryMapping(name = "categories")
    List<CategoryView> categoryList(@AuthenticationPrincipal Jwt jwt) {
        return categories.categories(CurrentUser.id(jwt));
    }

    @QueryMapping
    List<TagView> tags(@AuthenticationPrincipal Jwt jwt) {
        return categories.tags(CurrentUser.id(jwt));
    }

    @MutationMapping
    CategoryView createCategory(@Argument @Valid CategoryService.CreateCategoryInput input, @AuthenticationPrincipal Jwt jwt) {
        return categories.createCategory(CurrentUser.id(jwt), input);
    }

    @MutationMapping
    TagView createTag(@Argument @Valid CategoryService.CreateTagInput input, @AuthenticationPrincipal Jwt jwt) {
        return categories.createTag(CurrentUser.id(jwt), input);
    }

    @MutationMapping
    boolean deleteCategory(@Argument String id, @AuthenticationPrincipal Jwt jwt) {
        categories.deleteCategory(CurrentUser.id(jwt), GlobalId.decode("Category", id));
        return true;
    }

    @MutationMapping
    boolean deleteTag(@Argument String id, @AuthenticationPrincipal Jwt jwt) {
        categories.deleteTag(CurrentUser.id(jwt), GlobalId.decode("Tag", id));
        return true;
    }

    @BatchMapping(typeName = "Category", field = "usageCount")
    Map<CategoryView, Integer> categoryUsage(List<CategoryView> views) {
        Map<Long, Integer> counts = categories.categoryUsage(views.stream().map(CategoryView::id).toList());
        Map<CategoryView, Integer> result = new HashMap<>();
        views.forEach(view -> result.put(view, counts.get(view.id())));
        return result;
    }

    @BatchMapping(typeName = "Tag", field = "usageCount")
    Map<TagView, Integer> tagUsage(List<TagView> views) {
        Map<Long, Integer> counts = categories.tagUsage(views.stream().map(TagView::id).toList());
        Map<TagView, Integer> result = new HashMap<>();
        views.forEach(view -> result.put(view, counts.get(view.id())));
        return result;
    }

    @SchemaMapping(typeName = "Category", field = "id")
    String categoryId(CategoryView category) {
        return GlobalId.encode("Category", category.id());
    }

    @SchemaMapping(typeName = "Tag", field = "id")
    String tagId(TagView tag) {
        return GlobalId.encode("Tag", tag.id());
    }
}
