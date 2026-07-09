package com.edgeextrude.printshop.controller;

import com.edgeextrude.printshop.dto.OrderDtos.OrderRequest;
import com.edgeextrude.printshop.dto.OrderDtos.OrderResponse;
import com.edgeextrude.printshop.model.Model3D;
import com.edgeextrude.printshop.model.PrintOrder;
import com.edgeextrude.printshop.model.Service3D;
import com.edgeextrude.printshop.model.User;
import com.edgeextrude.printshop.repository.Model3DRepository;
import com.edgeextrude.printshop.repository.PrintOrderRepository;
import com.edgeextrude.printshop.repository.Service3DRepository;
import com.edgeextrude.printshop.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final PrintOrderRepository orderRepository;
    private final Model3DRepository modelRepository;
    private final Service3DRepository serviceRepository;
    private final UserRepository userRepository;

    public OrderController(PrintOrderRepository orderRepository,
                            Model3DRepository modelRepository,
                            Service3DRepository serviceRepository,
                            UserRepository userRepository) {
        this.orderRepository = orderRepository;
        this.modelRepository = modelRepository;
        this.serviceRepository = serviceRepository;
        this.userRepository = userRepository;
    }

    @PostMapping
    public OrderResponse create(@Valid @RequestBody OrderRequest request,
                                 @AuthenticationPrincipal UserDetails principal) {
        User customer = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new NoSuchElementException("User not found"));

        Model3D model = modelRepository.findById(request.modelId())
                .orElseThrow(() -> new NoSuchElementException("Model not found: " + request.modelId()));
        if (!model.getOwner().getId().equals(customer.getId())) {
            throw new IllegalArgumentException("You do not own this model");
        }

        Service3D service = serviceRepository.findById(request.serviceId())
                .filter(Service3D::isActive)
                .orElseThrow(() -> new NoSuchElementException("Service not found or inactive: " + request.serviceId()));

        model.setEstimatedWeightGrams(request.estimatedWeightGrams());
        modelRepository.save(model);

        BigDecimal materialCost = service.getPricePerGram()
                .multiply(BigDecimal.valueOf(request.estimatedWeightGrams()))
                .multiply(BigDecimal.valueOf(request.quantity()));
        // baseFee is a minimum job fee (floor), not an additive charge — see constant.csv
        BigDecimal quotedPrice = materialCost.max(service.getBaseFee());

        PrintOrder order = new PrintOrder();
        order.setCustomer(customer);
        order.setModel(model);
        order.setService(service);
        order.setQuantity(request.quantity());
        order.setQuotedPrice(quotedPrice);
        order.setNotes(request.notes());
        orderRepository.save(order);

        return toResponse(order);
    }

    @GetMapping("/mine")
    public List<OrderResponse> mine(@AuthenticationPrincipal UserDetails principal) {
        User customer = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        return orderRepository.findByCustomerIdOrderByCreatedAtDesc(customer.getId()).stream()
                .map(OrderController::toResponse)
                .toList();
    }

    static OrderResponse toResponse(PrintOrder o) {
        return new OrderResponse(
                o.getId(),
                o.getModel().getId(), o.getModel().getName(),
                o.getService().getId(), o.getService().getName(),
                o.getQuantity(), o.getStatus(), o.getQuotedPrice(), o.getNotes(), o.getCreatedAt());
    }
}
