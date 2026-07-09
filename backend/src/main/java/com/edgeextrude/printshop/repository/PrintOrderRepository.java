package com.edgeextrude.printshop.repository;

import com.edgeextrude.printshop.model.PrintOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PrintOrderRepository extends JpaRepository<PrintOrder, Long> {
    List<PrintOrder> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
    List<PrintOrder> findAllByOrderByCreatedAtDesc();
}
