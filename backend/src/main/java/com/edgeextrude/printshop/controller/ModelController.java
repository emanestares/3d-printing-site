package com.edgeextrude.printshop.controller;

import com.edgeextrude.printshop.dto.ModelDtos.ModelResponse;
import com.edgeextrude.printshop.dto.ModelDtos.ViewUrlResponse;
import com.edgeextrude.printshop.model.Model3D;
import com.edgeextrude.printshop.model.User;
import com.edgeextrude.printshop.repository.Model3DRepository;
import com.edgeextrude.printshop.repository.UserRepository;
import com.edgeextrude.printshop.service.ModelStorage;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/models")
public class ModelController {

    private final Model3DRepository modelRepository;
    private final UserRepository userRepository;
    private final ModelStorage storageService;

    public ModelController(Model3DRepository modelRepository,
                            UserRepository userRepository,
                            ModelStorage storageService) {
        this.modelRepository = modelRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
    }

    @PostMapping(consumes = "multipart/form-data")
    public ModelResponse upload(@RequestParam("file") MultipartFile file,
                                 @RequestParam(value = "name", required = false) String name,
                                 @AuthenticationPrincipal UserDetails principal) {
        User owner = currentUser(principal);
        String key = storageService.upload(file, owner.getId());

        Model3D model = new Model3D();
        model.setName(name != null && !name.isBlank() ? name : file.getOriginalFilename());
        model.setFileFormat(key.substring(key.lastIndexOf('.') + 1));
        model.setStorageKey(key);
        model.setOwner(owner);
        modelRepository.save(model);

        return toResponse(model);
    }

    @GetMapping("/mine")
    public List<ModelResponse> mine(@AuthenticationPrincipal UserDetails principal) {
        User owner = currentUser(principal);
        return modelRepository.findByOwnerId(owner.getId()).stream()
                .map(ModelController::toResponse)
                .toList();
    }

    @GetMapping("/{id}/view-url")
    public ViewUrlResponse viewUrl(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        Model3D model = modelRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Model not found: " + id));

        User requester = currentUser(principal);
        boolean isOwner = model.getOwner().getId().equals(requester.getId());
        boolean isAdmin = requester.getRole() == com.edgeextrude.printshop.model.Role.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new IllegalArgumentException("You do not have access to this model");
        }

        String url = storageService.presignedDownloadUrl(model.getStorageKey());
        return new ViewUrlResponse(url, model.getFileFormat());
    }

    private User currentUser(UserDetails principal) {
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new NoSuchElementException("User not found"));
    }

    static ModelResponse toResponse(Model3D m) {
        return new ModelResponse(m.getId(), m.getName(), m.getFileFormat(),
                m.getEstimatedWeightGrams(), m.getUploadedAt());
    }
}
