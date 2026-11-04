package com.baboux.perso.habittracker.controller;

import com.baboux.perso.habittracker.category.CategoryService;
import com.baboux.perso.habittracker.category.CategoryService.CategoryView;
import com.baboux.perso.habittracker.category.CategoryService.TagView;
import com.baboux.perso.habittracker.task.GlobalId;
import com.baboux.perso.habittracker.user.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Controller;

import java.util.List;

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

    @SchemaMapping(typeName = "Category", field = "id")
    String categoryId(CategoryView category) {
        return GlobalId.encode("Category", category.id());
    }

    @SchemaMapping(typeName = "Tag", field = "id")
    String tagId(TagView tag) {
        return GlobalId.encode("Tag", tag.id());
    }
}
