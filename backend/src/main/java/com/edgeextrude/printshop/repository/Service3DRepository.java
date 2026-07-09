package com.edgeextrude.printshop.repository;

import com.edgeextrude.printshop.model.Service3D;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface Service3DRepository extends JpaRepository<Service3D, Long> {
    List<Service3D> findByActiveTrue();
}
