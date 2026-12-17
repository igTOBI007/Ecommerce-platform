package com.aadil.ecommerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aadil.ecommerce.dto.CategoryRequest;
import com.aadil.ecommerce.dto.CategoryResponse;
import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.exception.ConflictException;
import com.aadil.ecommerce.exception.ResourceNotFoundException;
import com.aadil.ecommerce.mapper.CategoryMapper;
import com.aadil.ecommerce.repository.CategoryRepository;
import com.aadil.ecommerce.repository.ProductRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductRepository productRepository;

    @Spy
    private CategoryMapper categoryMapper = new CategoryMapper();

    @InjectMocks
    private CategoryService categoryService;

    private Category category(Long id, String name) {
        Category category = new Category();
        category.setId(id);
        category.setName(name);
        return category;
    }

    @Test
    void findAll_returnsTheCategories() {
        when(categoryRepository.findAll(any(Sort.class)))
                .thenReturn(List.of(category(1L, "Books"), category(2L, "Toys")));

        List<CategoryResponse> result = categoryService.findAll();

        assertThat(result).extracting(CategoryResponse::name).containsExactly("Books", "Toys");
    }

    @Test
    void findById_returnsTheCategory() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category(1L, "Books")));

        assertThat(categoryService.findById(1L).name()).isEqualTo("Books");
    }

    @Test
    void findById_throwsNotFound_whenTheCategoryDoesNotExist() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void create_savesTheCategoryAndReturnsIt() {
        when(categoryRepository.existsByNameIgnoreCase("Books")).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).thenAnswer(call -> call.getArgument(0));

        CategoryResponse response = categoryService.create(new CategoryRequest("  Books ", "Paper"));

        assertThat(response.name()).isEqualTo("Books");
        verify(categoryRepository).save(any(Category.class));
    }

    @Test
    void create_throwsConflict_whenTheNameIsTaken() {
        when(categoryRepository.existsByNameIgnoreCase("Books")).thenReturn(true);

        assertThatThrownBy(() -> categoryService.create(new CategoryRequest("Books", null)))
                .isInstanceOf(ConflictException.class);

        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void update_changesTheNameAndTheDescription() {
        Category existing = category(1L, "Old");
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("New", 1L)).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).thenAnswer(call -> call.getArgument(0));

        CategoryResponse response = categoryService.update(1L, new CategoryRequest("New", "Fresh"));

        assertThat(response.name()).isEqualTo("New");
        assertThat(existing.getDescription()).isEqualTo("Fresh");
    }

    @Test
    void update_throwsConflict_whenAnotherCategoryHasTheName() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category(1L, "Old")));
        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("Taken", 1L)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.update(1L, new CategoryRequest("Taken", null)))
                .isInstanceOf(ConflictException.class);

        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void update_throwsNotFound_whenTheCategoryDoesNotExist() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.update(99L, new CategoryRequest("Any", null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void delete_removesACategoryWithoutProducts() {
        Category existing = category(1L, "Books");
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.existsByCategoryId(1L)).thenReturn(false);

        categoryService.delete(1L);

        verify(categoryRepository).delete(existing);
    }

    @Test
    void delete_throwsConflict_whenProductsStillUseTheCategory() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category(1L, "Books")));
        when(productRepository.existsByCategoryId(1L)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.delete(1L))
                .isInstanceOf(ConflictException.class);

        verify(categoryRepository, never()).delete(any(Category.class));
    }

    @Test
    void delete_throwsNotFound_whenTheCategoryDoesNotExist() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}