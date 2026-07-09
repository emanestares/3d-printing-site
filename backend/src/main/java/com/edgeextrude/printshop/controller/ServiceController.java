package com.edgeextrude.printshop.controller;

import com.edgeextrude.printshop.dto.ServiceDtos.ServiceResponse;
import com.edgeextrude.printshop.model.Service3D;
import com.edgeextrude.printshop.repository.Service3DRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/services")
public class ServiceController {

    private final Service3DRepository serviceRepository;

    public ServiceController(Service3DRepository serviceRepository) {
        this.serviceRepository = serviceRepository;
    }

    @GetMapping
    public List<ServiceResponse> listActiveServices() {
        return serviceRepository.findByActiveTrue().stream()
                .map(ServiceController::toResponse)
                .toList();
    }

    static ServiceResponse toResponse(Service3D s) {
        return new ServiceResponse(s.getId(), s.getName(), s.getDescription(), s.getMaterial(),
                s.getPricePerGram(), s.getBaseFee(), s.isActive());
    }
}
