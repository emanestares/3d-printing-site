package com.edgeextrude.printshop.repository;

import com.edgeextrude.printshop.model.Model3D;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface Model3DRepository extends JpaRepository<Model3D, Long> {
    List<Model3D> findByOwnerId(Long ownerId);
}
