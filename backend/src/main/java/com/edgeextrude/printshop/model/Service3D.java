package com.edgeextrude.printshop.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "service3d")
@Getter
@Setter
public class Service3D {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String description;

    /** e.g. PLA, ABS, PETG, RESIN */
    @Column(nullable = false)
    private String material;

    @Column(nullable = false)
    private BigDecimal pricePerGram;

    @Column(nullable = false)
    private BigDecimal baseFee;

    @Column(nullable = false)
    private boolean active = true;
}
