package com.residentportal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.residentportal.model.AppUser;
import com.residentportal.model.MaintenanceRequest;
import com.residentportal.model.RegistrationStatus;
import com.residentportal.model.RequestStatus;
import com.residentportal.model.Role;
import com.residentportal.model.UserDocument;
import com.residentportal.repository.MaintenanceRequestRepository;
import com.residentportal.repository.AppUserRepository;
import com.residentportal.service.DocumentStorageService;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:portal-flow-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "portal.storage.document-root=target/test-document-storage",
        "portal.storage.maintenance-photo-root=target/test-maintenance-photo-storage"
})
class PortalFlowTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private MaintenanceRequestRepository requestRepository;

    @Autowired
    private DocumentStorageService documentStorageService;

    @Test
    @Transactional
    void residentFlowMovesFromRegistrationToActiveAfterApprovalDocsAndOtp() throws Exception {
        String username = "resident-flow";

        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", username)
                        .param("password", "resident123")
                        .param("name", "Flow Resident")
                        .param("roomNumber", "404")
                        .param("building", "A Block")
                        .param("phoneNumber", "9876543210")
                        .param("captcha", "7"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        AppUser resident = userRepository.findByUsername(username).orElseThrow();
        assertThat(resident.getStatus()).isEqualTo(RegistrationStatus.PENDING_ADMIN);

        mockMvc.perform(post("/admin/users/{id}/approve", resident.getId())
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));

        MockMultipartFile doc1 = new MockMultipartFile("documents", "doc1.txt", "text/plain", "one".getBytes());
        MockMultipartFile doc2 = new MockMultipartFile("documents", "doc2.txt", "text/plain", "two".getBytes());
        MockMultipartFile doc3 = new MockMultipartFile("documents", "doc3.txt", "text/plain", "three".getBytes());

        mockMvc.perform(multipart("/onboarding/documents")
                        .file(doc1)
                        .file(doc2)
                        .file(doc3)
                        .param("personalEmail", "resident@example.com")
                        .with(user(username).roles("USER"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/onboarding/otp"));

        resident = userRepository.findByUsername(username).orElseThrow();
        assertThat(resident.getStatus()).isEqualTo(RegistrationStatus.OTP_PENDING);
        assertThat(resident.getDocuments()).hasSize(3);
        assertThat(resident.getOtpCode()).hasSize(6);
        UserDocument uploadedDocument = resident.getDocuments().getFirst();
        assertThat(uploadedDocument.getStoragePath()).isNotBlank();
        assertThat(Files.exists(documentStorageService.root().resolve(uploadedDocument.getStoragePath()))).isTrue();

        mockMvc.perform(get("/admin/documents/{id}/download", uploadedDocument.getId())
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/onboarding/otp")
                        .param("otp", resident.getOtpCode())
                        .with(user(username).roles("USER"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/logout"));

        resident = userRepository.findByUsername(username).orElseThrow();
        assertThat(resident.getStatus()).isEqualTo(RegistrationStatus.ACTIVE);
        assertThat(resident.getOtpCode()).isNull();
    }

    @Test
    @Transactional
    void userOwnerAndAdminCanManageMaintenanceRequestsWithinTheirPermissions() throws Exception {
        AppUser resident = activeUser("tenant-a", "Tenant A", "A Block", "301");
        AppUser owner = userRepository.findByUsername("ownerA").orElseThrow();

        MockMultipartFile photo = new MockMultipartFile(
                "photos",
                "leak.png",
                "image/png",
                new byte[] {1, 2, 3});

        mockMvc.perform(multipart("/user/requests")
                        .file(photo)
                        .param("title", "Leaking pipe")
                        .param("description", "Water leak near the kitchen sink")
                        .with(user(resident.getUsername()).roles("USER"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/user"));

        MaintenanceRequest request = requestRepository.findByCreatedByOrderByCreatedAtDesc(resident).getFirst();
        assertThat(request.getBuilding()).isEqualTo("A Block");
        assertThat(request.getStatus()).isEqualTo(RequestStatus.OPEN);
        assertThat(request.getPhotos()).hasSize(1);

        mockMvc.perform(get("/maintenance-photos/{id}/download", request.getPhotos().getFirst().getId())
                        .with(user(resident.getUsername()).roles("USER")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/owner/requests/{id}/update", request.getId())
                        .param("technicianName", "Ravi Electric and Plumbing")
                        .param("ownerNotes", "Technician called")
                        .param("status", "IN_PROGRESS")
                        .with(user(owner.getUsername()).roles("OWNER"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/owner"));

        request = requestRepository.findById(request.getId()).orElseThrow();
        assertThat(request.getTechnicianName()).isEqualTo("Ravi Electric and Plumbing");
        assertThat(request.getStatus()).isEqualTo(RequestStatus.IN_PROGRESS);

        mockMvc.perform(post("/admin/requests/{id}/update", request.getId())
                        .param("title", request.getTitle())
                        .param("description", request.getDescription())
                        .param("technicianName", request.getTechnicianName())
                        .param("ownerNotes", "Verified by admin")
                        .param("status", "CLEARED")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));

        request = requestRepository.findById(request.getId()).orElseThrow();
        assertThat(request.getStatus()).isEqualTo(RequestStatus.CLEARED);
        assertThat(request.getOwnerNotes()).isEqualTo("Verified by admin");
    }

    private AppUser activeUser(String username, String name, String building, String roomNumber) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPassword("encoded");
        user.setRole(Role.USER);
        user.setStatus(RegistrationStatus.ACTIVE);
        user.setName(name);
        user.setBuilding(building);
        user.setRoomNumber(roomNumber);
        user.setPhoneNumber("9876543210");
        return userRepository.save(user);
    }
}
