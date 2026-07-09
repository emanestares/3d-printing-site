package com.edgeextrude.printshop.config;

import com.edgeextrude.printshop.model.Role;
import com.edgeextrude.printshop.model.Service3D;
import com.edgeextrude.printshop.model.User;
import com.edgeextrude.printshop.repository.Service3DRepository;
import com.edgeextrude.printshop.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Bootstraps the first admin account from ADMIN_EMAIL/ADMIN_PASSWORD env vars (if no admin
 * exists yet) and seeds a couple of default printing services so the app isn't empty on first run.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final Service3DRepository serviceRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email}")
    private String adminEmail;

    @Value("${app.admin.password}")
    private String adminPassword;

    public DataSeeder(UserRepository userRepository,
                       Service3DRepository serviceRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.serviceRepository = serviceRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seedAdmin();
        seedServices();
    }

    private void seedAdmin() {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            return;
        }
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }

        User admin = userRepository.findByEmail(adminEmail).orElseGet(User::new);
        admin.setEmail(adminEmail);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setFullName("Administrator");
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);
        log.info("Seeded admin account for {}", adminEmail);
    }

    /**
     * Pricing matches backend/data/constant.csv (PLA/PETG/ABS = 2/gram, TPU = 3.5/gram, all in
     * Pesos, 50 minimum job fee). Service3D.baseFee is used as that floor, not an additive fee —
     * see OrderController, where quotedPrice = max(materialCost, baseFee).
     */
    private void seedServices() {
        if (serviceRepository.count() > 0) {
            return;
        }

        BigDecimal minimumJobFee = new BigDecimal("50.00");

        Service3D fdmPla = new Service3D();
        fdmPla.setName("FDM - PLA");
        fdmPla.setDescription("Standard fused deposition modeling print in PLA. Good for prototypes and display models.");
        fdmPla.setMaterial("PLA");
        fdmPla.setPricePerGram(new BigDecimal("2.00"));
        fdmPla.setBaseFee(minimumJobFee);
        fdmPla.setActive(true);

        Service3D fdmPetg = new Service3D();
        fdmPetg.setName("FDM - PETG");
        fdmPetg.setDescription("Tougher, more heat-resistant FDM print. Good for functional parts.");
        fdmPetg.setMaterial("PETG");
        fdmPetg.setPricePerGram(new BigDecimal("2.00"));
        fdmPetg.setBaseFee(minimumJobFee);
        fdmPetg.setActive(true);

        Service3D fdmAbs = new Service3D();
        fdmAbs.setName("FDM - ABS");
        fdmAbs.setDescription("Durable, impact-resistant FDM print. Good for functional, load-bearing parts.");
        fdmAbs.setMaterial("ABS");
        fdmAbs.setPricePerGram(new BigDecimal("2.00"));
        fdmAbs.setBaseFee(minimumJobFee);
        fdmAbs.setActive(true);

        Service3D fdmTpu = new Service3D();
        fdmTpu.setName("FDM - TPU");
        fdmTpu.setDescription("Flexible FDM print in TPU. Good for gaskets, phone cases, and parts needing some give.");
        fdmTpu.setMaterial("TPU");
        fdmTpu.setPricePerGram(new BigDecimal("3.50"));
        fdmTpu.setBaseFee(minimumJobFee);
        fdmTpu.setActive(true);

        serviceRepository.save(fdmPla);
        serviceRepository.save(fdmPetg);
        serviceRepository.save(fdmAbs);
        serviceRepository.save(fdmTpu);
        log.info("Seeded default printing services from constant.csv pricing");
    }
}
