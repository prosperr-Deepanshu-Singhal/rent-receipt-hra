package com.rentreceipt.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;

/** A city that gets the 50% HRA limit from a given date. */
@Entity
@Table(name = "metro_city")
@IdClass(MetroCity.Key.class)
@Getter
@NoArgsConstructor
public class MetroCity {
    @Id
    private String city;

    @Id
    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    @Column(name = "source_url")
    private String sourceUrl;

    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private String city;
        private LocalDate effectiveFrom;
    }
}
