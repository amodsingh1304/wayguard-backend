package com.wayguard.backend.config;

import com.wayguard.backend.model.Category;
import com.wayguard.backend.model.PlaceType;
import com.wayguard.backend.repository.CategoryRepository;
import com.wayguard.backend.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataSeeder {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    @Bean
    CommandLineRunner seed(CategoryRepository categoryRepository) {
        return args -> {
            int created = 0;
            for (PlaceType type : PlaceType.values()) {
                if (categoryRepository.findByType(type).isEmpty()) {
                    Category category = new Category();
                    category.setName(StringUtils.capitalizeWords(type.name()));
                    category.setType(type);
                    category.setDescription(type.name() + " places");
                    categoryRepository.save(category);
                    created++;
                }
            }
            log.info("Category seeding complete: {} created, {} total", created, categoryRepository.count());
        };
    }
}
