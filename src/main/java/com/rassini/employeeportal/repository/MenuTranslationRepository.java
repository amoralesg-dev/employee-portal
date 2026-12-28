package com.rassini.employeeportal.repository;

import com.rassini.employeeportal.entity.MenuTranslationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MenuTranslationRepository extends JpaRepository<MenuTranslationEntity, Long> {

    Optional<MenuTranslationEntity> findByMenuIdAndLocaleIgnoreCase(Long menuId, String locale);

    List<MenuTranslationEntity> findByMenuIdInAndLocaleIgnoreCase(Collection<Long> menuIds, String locale);
}
