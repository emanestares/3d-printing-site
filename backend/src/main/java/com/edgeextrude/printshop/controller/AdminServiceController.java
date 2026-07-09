package com.edgeextrude.printshop.controller;

import com.edgeextrude.printshop.dto.ServiceDtos.ServiceRequest;
import com.edgeextrude.printshop.dto.ServiceDtos.ServiceResponse;
import com.edgeextrude.printshop.model.Service3D;
import com.edgeextrude.printshop.repository.Service3DRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/admin/services")
public class AdminServiceController {

    private final Service3DRepository serviceRepository;

    public AdminServiceController(Service3DRepository serviceRepository) {
        this.serviceRepository = serviceRepository;
    }

    @GetMapping
    public List<ServiceResponse> listAll() {
        return serviceRepository.findAll().stream()
                .map(ServiceController::toResponse)
                .toList();
    }

    @PostMapping
    public ServiceResponse create(@Valid @RequestBody ServiceRequest request) {
        Service3D service = new Service3D();
        applyRequest(service, request);
        serviceRepository.save(service);
        return ServiceController.toResponse(service);
    }

    @PutMapping("/{id}")
    public ServiceResponse update(@PathVariable Long id, @Valid @RequestBody ServiceRequest request) {
        Service3D service = serviceRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Service not found: " + id));
        applyRequest(service, request);
        serviceRepository.save(service);
        return ServiceController.toResponse(service);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        serviceRepository.deleteById(id);
    }

    private void applyRequest(Service3D service, ServiceRequest request) {
        service.setName(request.name());
        service.setDescription(request.description());
        service.setMaterial(request.material());
        service.setPricePerGram(request.pricePerGram());
        service.setBaseFee(request.baseFee());
        service.setActive(request.active());
    }
}
