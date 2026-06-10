package com.residentportal.controller;

import com.residentportal.model.AppUser;
import com.residentportal.model.MaintenanceRequest;
import com.residentportal.model.MaintenancePhoto;
import com.residentportal.model.RegistrationStatus;
import com.residentportal.model.RequestStatus;
import com.residentportal.model.Role;
import com.residentportal.model.UserDocument;
import com.residentportal.model.LeaseStatus;
import com.residentportal.repository.MaintenanceRequestRepository;
import com.residentportal.repository.MaintenancePhotoRepository;
import com.residentportal.repository.AppUserRepository;
import com.residentportal.repository.LeaseRepository;
import com.residentportal.repository.PaymentTransactionRepository;
import com.residentportal.repository.RentalUnitRepository;
import com.residentportal.repository.UserDocumentRepository;
import com.residentportal.service.DocumentStorageService;
import com.residentportal.service.FinanceService;
import com.residentportal.service.MaintenancePhotoStorageService;
import com.residentportal.service.RecaptchaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.http.HttpStatus;

@Controller
public class PortalController {
    private static final long MAX_DOCUMENT_SIZE = 2 * 1024 * 1024;
    private static final int MAX_MAINTENANCE_PHOTOS = 5;

    private final AppUserRepository userRepository;
    private final MaintenanceRequestRepository requestRepository;
    private final MaintenancePhotoRepository photoRepository;
    private final UserDocumentRepository documentRepository;
    private final LeaseRepository leaseRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final RentalUnitRepository unitRepository;
    private final DocumentStorageService documentStorageService;
    private final MaintenancePhotoStorageService photoStorageService;
    private final FinanceService financeService;
    private final RecaptchaService recaptchaService;
    private final PasswordEncoder passwordEncoder;
    private final Random random = new Random();

    public PortalController(
            AppUserRepository userRepository,
            MaintenanceRequestRepository requestRepository,
            MaintenancePhotoRepository photoRepository,
            UserDocumentRepository documentRepository,
            LeaseRepository leaseRepository,
            PaymentTransactionRepository transactionRepository,
            RentalUnitRepository unitRepository,
            DocumentStorageService documentStorageService,
            MaintenancePhotoStorageService photoStorageService,
            FinanceService financeService,
            RecaptchaService recaptchaService,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.requestRepository = requestRepository;
        this.photoRepository = photoRepository;
        this.documentRepository = documentRepository;
        this.leaseRepository = leaseRepository;
        this.transactionRepository = transactionRepository;
        this.unitRepository = unitRepository;
        this.documentStorageService = documentStorageService;
        this.photoStorageService = photoStorageService;
        this.financeService = financeService;
        this.recaptchaService = recaptchaService;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/")
    String welcome() {
        return "welcome";
    }

    @GetMapping("/login")
    String login(Model model) {
        addRecaptchaAttributes(model);
        return "login";
    }

    @GetMapping("/register")
    String register(Model model) {
        model.addAttribute("registrationForm", new RegistrationForm());
        model.addAttribute("buildings", buildings());
        addRecaptchaAttributes(model);
        return "register";
    }

    @PostMapping("/register")
    String submitRegistration(
            @Valid @ModelAttribute RegistrationForm registrationForm,
            BindingResult bindingResult,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (!recaptchaService.verify(request)) {
            bindingResult.rejectValue("captcha", "captcha.invalid", "reCAPTCHA verification failed");
        }
        if (userRepository.existsByUsername(registrationForm.getUsername())) {
            bindingResult.rejectValue("username", "username.exists", "Username is already taken");
        }
        if (bindingResult.hasErrors()) {
            model.addAttribute("buildings", buildings());
            addRecaptchaAttributes(model);
            return "register";
        }

        AppUser user = new AppUser();
        user.setUsername(registrationForm.getUsername());
        user.setPassword(passwordEncoder.encode(registrationForm.getPassword()));
        user.setName(registrationForm.getName());
        user.setRoomNumber(registrationForm.getRoomNumber());
        user.setBuilding(registrationForm.getBuilding());
        user.setPhoneNumber(registrationForm.getPhoneNumber());
        user.setStatus(RegistrationStatus.PENDING_ADMIN);
        user.setRole(Role.USER);
        userRepository.save(user);

        redirectAttributes.addFlashAttribute("message", "Registration received. Login to view your approval status.");
        return "redirect:/login";
    }

    @GetMapping("/dashboard")
    String dashboard(Principal principal) {
        AppUser user = currentUser(principal);
        if (user.getRole() == Role.ADMIN) {
            return "redirect:/admin";
        }
        if (user.getRole() == Role.OWNER) {
            return "redirect:/owner";
        }
        if (user.getStatus() == RegistrationStatus.ACTIVE) {
            return "redirect:/user";
        }
        if (user.getStatus() == RegistrationStatus.APPROVED_NEEDS_DOCUMENTS) {
            return "redirect:/onboarding/documents";
        }
        if (user.getStatus() == RegistrationStatus.OTP_PENDING) {
            return "redirect:/onboarding/otp";
        }
        return "redirect:/registration/pending";
    }

    @GetMapping("/registration/pending")
    String pending(Principal principal, Model model) {
        model.addAttribute("user", currentUser(principal));
        return "pending";
    }

    @GetMapping("/onboarding/documents")
    String documents(Principal principal, Model model) {
        AppUser user = currentUser(principal);
        if (user.getStatus() != RegistrationStatus.APPROVED_NEEDS_DOCUMENTS) {
            return "redirect:/dashboard";
        }
        model.addAttribute("user", user);
        return "documents";
    }

    @PostMapping("/onboarding/documents")
    @Transactional
    String uploadDocuments(
            Principal principal,
            @RequestParam String personalEmail,
            @RequestParam("documents") MultipartFile[] documents,
            RedirectAttributes redirectAttributes) throws IOException {
        AppUser user = currentUser(principal);
        if (documents.length != 3) {
            redirectAttributes.addFlashAttribute("error", "Exactly 3 documents are required.");
            return "redirect:/onboarding/documents";
        }

        for (MultipartFile file : documents) {
            if (file.isEmpty()) {
                redirectAttributes.addFlashAttribute("error", "All 3 document files are required.");
                return "redirect:/onboarding/documents";
            }
            if (file.getSize() > MAX_DOCUMENT_SIZE) {
                redirectAttributes.addFlashAttribute("error", "Each document must be less than 2 MB.");
                return "redirect:/onboarding/documents";
            }
        }

        user.getDocuments().forEach(documentStorageService::delete);
        user.getDocuments().clear();
        for (int i = 0; i < documents.length; i++) {
            MultipartFile file = documents[i];
            UserDocument document = new UserDocument();
            document.setDocumentName("Document " + (i + 1));
            document.setFileName(file.getOriginalFilename());
            document.setContentType(file.getContentType());
            document.setSizeBytes(file.getSize());
            document.setStoragePath(documentStorageService.store(user, file));
            user.addDocument(document);
        }
        user.setPersonalEmail(personalEmail);
        user.setOtpCode(String.valueOf(100000 + random.nextInt(900000)));
        user.setOtpGeneratedAt(LocalDateTime.now());
        user.setStatus(RegistrationStatus.OTP_PENDING);
        userRepository.save(user);

        redirectAttributes.addFlashAttribute("message", "OTP generated for " + personalEmail + ". Demo OTP: " + user.getOtpCode());
        return "redirect:/onboarding/otp";
    }

    @GetMapping("/onboarding/otp")
    String otp(Principal principal, Model model) {
        AppUser user = currentUser(principal);
        if (user.getStatus() != RegistrationStatus.OTP_PENDING) {
            return "redirect:/dashboard";
        }
        model.addAttribute("user", user);
        return "otp";
    }

    @PostMapping("/onboarding/otp")
    String verifyOtp(Principal principal, @RequestParam String otp, RedirectAttributes redirectAttributes) {
        AppUser user = currentUser(principal);
        if (!otp.equals(user.getOtpCode())) {
            redirectAttributes.addFlashAttribute("error", "Invalid OTP. Please try again.");
            return "redirect:/onboarding/otp";
        }
        user.setOtpCode(null);
        user.setStatus(RegistrationStatus.ACTIVE);
        userRepository.save(user);
        redirectAttributes.addFlashAttribute("message", "Verification complete. Please login again.");
        return "redirect:/logout";
    }

    @GetMapping("/user")
    String userPage(Principal principal, Model model) {
        AppUser user = currentUser(principal);
        model.addAttribute("user", user);
        model.addAttribute("requests", requestRepository.findByCreatedByOrderByCreatedAtDesc(user));
        model.addAttribute("activeLease", leaseRepository.findByTenantAndStatus(user, LeaseStatus.ACTIVE).orElse(null));
        model.addAttribute("transactions", transactionRepository.findByTenantOrderByInvoiceDateDesc(user));
        return "user";
    }

    @PostMapping("/user/requests")
    String createUserRequest(
            Principal principal,
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam(value = "photos", required = false) MultipartFile[] photos,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUser(principal);
        if (user.getStatus() != RegistrationStatus.ACTIVE || user.getRole() != Role.USER) {
            return "redirect:/dashboard";
        }

        if (!validMaintenancePhotos(photos, redirectAttributes)) {
            return "redirect:/user";
        }

        MaintenanceRequest request = new MaintenanceRequest();
        request.setTitle(title);
        request.setDescription(description);
        request.setBuilding(user.getBuilding());
        request.setRoomNumber(user.getRoomNumber());
        request.setRequesterName(user.getName());
        request.setCreatedBy(user);
        requestRepository.save(request);

        if (photos != null) {
            for (MultipartFile photoFile : photos) {
                if (photoFile.isEmpty()) {
                    continue;
                }
                try {
                    MaintenancePhoto photo = new MaintenancePhoto();
                    photo.setFileName(photoFile.getOriginalFilename());
                    photo.setContentType(photoFile.getContentType());
                    photo.setSizeBytes(photoFile.getSize());
                    photo.setStoragePath(photoStorageService.store(request, photoFile));
                    request.addPhoto(photo);
                } catch (IOException e) {
                    redirectAttributes.addFlashAttribute("error", "Unable to store one of the uploaded photos.");
                    return "redirect:/user";
                }
            }
            requestRepository.save(request);
        }

        redirectAttributes.addFlashAttribute("message", "Request sent to your building owner.");
        return "redirect:/user";
    }

    @GetMapping("/maintenance-photos/{id}/download")
    ResponseEntity<Resource> downloadMaintenancePhoto(Principal principal, @PathVariable Long id) {
        AppUser user = currentUser(principal);
        MaintenancePhoto photo = photoRepository.findWithRequestById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        MaintenanceRequest request = photo.getRequest();
        boolean allowed = user.getRole() == Role.ADMIN
                || (user.getRole() == Role.OWNER && request.getBuilding().equals(user.getBuilding()))
                || request.getCreatedBy().getId().equals(user.getId());
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        try {
            Resource resource = photoStorageService.load(photo);
            String contentType = photo.getContentType() == null || photo.getContentType().isBlank()
                    ? "application/octet-stream"
                    : photo.getContentType();
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + photo.getFileName() + "\"")
                    .header(HttpHeaders.CONTENT_TYPE, contentType)
                    .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(photo.getSizeBytes()))
                    .body(resource);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Maintenance photo is not available", e);
        }
    }

    @PostMapping("/user/requests/{id}/cancel")
    String cancelUserRequest(Principal principal, @PathVariable Long id) {
        AppUser user = currentUser(principal);
        requestRepository.findById(id).ifPresent(request -> {
            if (request.getCreatedBy().getId().equals(user.getId())
                    && request.getStatus() != RequestStatus.CLEARED) {
                request.setStatus(RequestStatus.CANCELLED);
                requestRepository.save(request);
            }
        });
        return "redirect:/user";
    }

    @GetMapping("/owner")
    String owner(Principal principal, Model model) {
        AppUser owner = currentUser(principal);
        model.addAttribute("owner", owner);
        model.addAttribute("tenants", userRepository.findByBuildingAndRoleAndStatusOrderByBuildingAscRoomNumberAsc(
                owner.getBuilding(),
                Role.USER,
                RegistrationStatus.ACTIVE));
        model.addAttribute("requests", requestRepository.findByBuildingOrderByCreatedAtDesc(owner.getBuilding()));
        model.addAttribute("requestStatuses", RequestStatus.values());
        return "owner";
    }

    @PostMapping("/owner/requests/{id}/update")
    String updateOwnerRequest(
            Principal principal,
            @PathVariable Long id,
            @RequestParam String technicianName,
            @RequestParam String ownerNotes,
            @RequestParam RequestStatus status) {
        AppUser owner = currentUser(principal);
        requestRepository.findById(id).ifPresent(request -> {
            if (request.getBuilding().equals(owner.getBuilding())
                    && status != RequestStatus.CANCELLED) {
                request.setTechnicianName(technicianName);
                request.setOwnerNotes(ownerNotes);
                request.setStatus(status);
                requestRepository.save(request);
            }
        });
        return "redirect:/owner";
    }

    @GetMapping("/admin")
    String admin(Model model) {
        model.addAttribute("pendingUsers", userRepository.findByStatus(RegistrationStatus.PENDING_ADMIN));
        model.addAttribute("allUsers", userRepository.findAllByOrderByBuildingAscRoomNumberAsc());
        model.addAttribute("tenants", userRepository.findByRoleAndStatusOrderByBuildingAscRoomNumberAsc(
                Role.USER,
                RegistrationStatus.ACTIVE));
        model.addAttribute("requests", requestRepository.findAllByOrderByBuildingAscCreatedAtDesc());
        model.addAttribute("requestStatuses", RequestStatus.values());
        model.addAttribute("buildings", buildings());
        model.addAttribute("documents", documentRepository.findAllByOrderByUserBuildingAscUserRoomNumberAscDocumentNameAsc());
        model.addAttribute("financeSummary", financeService.currentMonthSummary());
        model.addAttribute("units", unitRepository.findAllByOrderByBuildingAscRoomNumberAsc());
        model.addAttribute("leases", leaseRepository.findByStatusOrderByUnitBuildingAscUnitRoomNumberAsc(LeaseStatus.ACTIVE));
        model.addAttribute("transactions", transactionRepository.findAllByOrderByInvoiceDateDesc());
        return "admin";
    }

    @GetMapping("/admin/documents/{id}/download")
    ResponseEntity<Resource> downloadDocument(@PathVariable Long id) {
        UserDocument document = documentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        try {
            Resource resource = documentStorageService.load(document);
            String contentType = document.getContentType() == null || document.getContentType().isBlank()
                    ? "application/octet-stream"
                    : document.getContentType();
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + document.getFileName() + "\"")
                    .header(HttpHeaders.CONTENT_TYPE, contentType)
                    .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(document.getSizeBytes()))
                    .body(resource);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document file is not available", e);
        }
    }

    @PostMapping("/admin/users/{id}/approve")
    String approve(@PathVariable Long id) {
        userRepository.findById(id).ifPresent(user -> {
            if (user.getRole() == Role.USER) {
                user.setStatus(RegistrationStatus.APPROVED_NEEDS_DOCUMENTS);
                userRepository.save(user);
            }
        });
        return "redirect:/admin";
    }

    @PostMapping("/admin/requests")
    String createAdminRequest(
            Principal principal,
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam String building,
            @RequestParam String roomNumber,
            RedirectAttributes redirectAttributes) {
        AppUser admin = currentUser(principal);
        MaintenanceRequest request = new MaintenanceRequest();
        request.setTitle(title);
        request.setDescription(description);
        request.setBuilding(building);
        request.setRoomNumber(roomNumber);
        request.setRequesterName(admin.getName());
        request.setCreatedBy(admin);
        requestRepository.save(request);

        redirectAttributes.addFlashAttribute("message", "Admin request created.");
        return "redirect:/admin";
    }

    @PostMapping("/admin/requests/{id}/update")
    String updateAdminRequest(
            @PathVariable Long id,
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam String technicianName,
            @RequestParam String ownerNotes,
            @RequestParam RequestStatus status) {
        requestRepository.findById(id).ifPresent(request -> {
            request.setTitle(title);
            request.setDescription(description);
            request.setTechnicianName(technicianName);
            request.setOwnerNotes(ownerNotes);
            request.setStatus(status);
            requestRepository.save(request);
        });
        return "redirect:/admin";
    }

    @PostMapping("/admin/users/{id}/reject")
    String reject(@PathVariable Long id) {
        userRepository.findById(id).ifPresent(user -> {
            if (user.getRole() == Role.USER) {
                user.setStatus(RegistrationStatus.REJECTED);
                userRepository.save(user);
            }
        });
        return "redirect:/admin";
    }

    private AppUser currentUser(Principal principal) {
        return userRepository.findByUsername(principal.getName()).orElseThrow();
    }

    private List<String> buildings() {
        return List.of("A Block", "B Block", "C Block", "D Block");
    }

    private void addRecaptchaAttributes(Model model) {
        model.addAttribute("recaptchaEnabled", recaptchaService.isConfigured());
        model.addAttribute("recaptchaSiteKey", recaptchaService.siteKey());
    }

    private boolean validMaintenancePhotos(MultipartFile[] photos, RedirectAttributes redirectAttributes) {
        if (photos == null || photos.length == 0) {
            return true;
        }
        int populated = 0;
        for (MultipartFile photo : photos) {
            if (photo.isEmpty()) {
                continue;
            }
            populated++;
            if (populated > MAX_MAINTENANCE_PHOTOS) {
                redirectAttributes.addFlashAttribute("error", "Upload up to 5 maintenance photos.");
                return false;
            }
            if (photo.getSize() > MAX_DOCUMENT_SIZE) {
                redirectAttributes.addFlashAttribute("error", "Each maintenance photo must be less than 2 MB.");
                return false;
            }
            String contentType = photo.getContentType();
            if (contentType == null || !contentType.startsWith("image/")) {
                redirectAttributes.addFlashAttribute("error", "Maintenance uploads must be image files.");
                return false;
            }
        }
        return true;
    }
}
