package com.rassini.employeeportal.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "menu_translations",
        uniqueConstraints = @UniqueConstraint(name = "uq_menu_translations_menu_locale", columnNames = {"menu_id", "locale"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MenuTranslationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "menu_id", nullable = false)
    private Long menuId;

    @Column(name = "locale", nullable = false, length = 10)
    private String locale;

    @Column(name = "label", nullable = false, length = 150)
    private String label;
}
