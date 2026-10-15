package com.wayguard.backend.service;

import com.wayguard.backend.dto.CategoryResponse;
import com.wayguard.backend.model.Category;
import com.wayguard.backend.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public List<CategoryResponse> findAll() {
        List<Category> categories = categoryRepository.findAll();
        List<CategoryResponse> responses = new ArrayList<>();
        for (Category category : categories) {
            responses.add(new CategoryResponse(
                    category.getId(),
                    category.getName(),
                    category.getType(),
                    category.getDescription(),
                    category.getIcon()
            ));
        }
        return responses;
    }
}
