package com.edgeextrude.printshop.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "model3d")
@Getter
@Setter
public class Model3D {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** stl or obj */
    @Column(nullable = false)
    private String fileFormat;

    /** object key inside the Supabase "models" bucket */
    @Column(nullable = false)
    private String storageKey;

    /** customer-supplied estimated print weight, used for quoting until real slicing is added */
    private Double estimatedWeightGrams;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Column(nullable = false, updatable = false)
    private Instant uploadedAt = Instant.now();
}
