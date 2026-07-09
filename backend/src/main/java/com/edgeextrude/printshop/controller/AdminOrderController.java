package com.edgeextrude.printshop.controller;

import com.edgeextrude.printshop.dto.OrderDtos.OrderResponse;
import com.edgeextrude.printshop.dto.OrderDtos.StatusUpdateRequest;
import com.edgeextrude.printshop.model.PrintOrder;
import com.edgeextrude.printshop.repository.PrintOrderRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {

    private final PrintOrderRepository orderRepository;

    public AdminOrderController(PrintOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @GetMapping
    public List<OrderResponse> all() {
        return orderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(OrderController::toResponse)
                .toList();
    }

    @PatchMapping("/{id}/status")
    public OrderResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        PrintOrder order = orderRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Order not found: " + id));
        order.setStatus(request.status());
        orderRepository.save(order);
        return OrderController.toResponse(order);
    }
}
