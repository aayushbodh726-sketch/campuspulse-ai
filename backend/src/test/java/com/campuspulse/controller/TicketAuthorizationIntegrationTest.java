package com.campuspulse.controller;

import com.campuspulse.dto.CreateTicketRequest;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.dto.TicketActionDtos;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.TicketCategory;
import com.campuspulse.entity.TicketImpact;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.entity.TicketUrgency;
import com.campuspulse.entity.UserRole;
import com.campuspulse.repository.AnnouncementRepository;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.CampusTicketRepository;
import com.campuspulse.repository.DepartmentRepository;
import com.campuspulse.repository.EmailVerificationTokenRepository;
import com.campuspulse.repository.NotificationRepository;
import com.campuspulse.repository.PasswordResetTokenRepository;
import com.campuspulse.repository.RevokedTokenRepository;
import com.campuspulse.repository.TicketCategoryRepository;
import com.campuspulse.repository.TicketHistoryRepository;
import com.campuspulse.security.JwtService;
import com.campuspulse.security.UserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TicketAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private TicketCategoryRepository categoryRepository;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private CampusTicketRepository ticketRepository;

    @Autowired
    private TicketHistoryRepository historyRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private RevokedTokenRepository revokedTokenRepository;

    @Autowired
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    private Department itDept;
    private Department safetyDept;
    private TicketCategory wifiCategory;
    private TicketCategory safetyCategory;

    private AppUser studentA;
    private AppUser studentB;
    private AppUser itStaff;
    private AppUser safetyStaff;
    private AppUser admin;

    private String studentAToken;
    private String studentBToken;
    private String itStaffToken;
    private String safetyStaffToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        historyRepository.deleteAll();
        notificationRepository.deleteAll();
        ticketRepository.deleteAll();
        announcementRepository.deleteAll();
        emailVerificationTokenRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        revokedTokenRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();

        itDept = departmentRepository.save(new Department("IT Services", "it-services", "Campus Wi-Fi and labs"));
        safetyDept = departmentRepository.save(new Department("Campus Safety", "campus-safety", "Security and safety"));

        wifiCategory = categoryRepository.save(new TicketCategory("IT & Wi-Fi", "it-wifi", itDept));
        safetyCategory = categoryRepository.save(new TicketCategory("Campus Safety", "campus-safety", safetyDept));

        String encoded = passwordEncoder.encode("CampusPass1");
        studentA = new AppUser("Student A", "studenta@university.edu", encoded, UserRole.STUDENT, null);
        studentA.setEmailVerified(true);
        studentA = userRepository.save(studentA);

        studentB = new AppUser("Student B", "studentb@university.edu", encoded, UserRole.STUDENT, null);
        studentB.setEmailVerified(true);
        studentB = userRepository.save(studentB);

        itStaff = new AppUser("IT Staff", "itstaff@university.edu", encoded, UserRole.STAFF, itDept);
        itStaff.setEmailVerified(true);
        itStaff = userRepository.save(itStaff);

        safetyStaff = new AppUser("Safety Staff", "safetystaff@university.edu", encoded, UserRole.STAFF, safetyDept);
        safetyStaff.setEmailVerified(true);
        safetyStaff = userRepository.save(safetyStaff);

        admin = new AppUser("Campus Admin", "admin@university.edu", encoded, UserRole.ADMIN, null);
        admin.setEmailVerified(true);
        admin = userRepository.save(admin);

        studentAToken = jwtService.generateToken(new UserPrincipal(studentA)).token();
        studentBToken = jwtService.generateToken(new UserPrincipal(studentB)).token();
        itStaffToken = jwtService.generateToken(new UserPrincipal(itStaff)).token();
        safetyStaffToken = jwtService.generateToken(new UserPrincipal(safetyStaff)).token();
        adminToken = jwtService.generateToken(new UserPrincipal(admin)).token();
    }

    @Test
    void enforcesCrossUserAndCrossDepartmentAccessAndWorkflowTransitions() throws Exception {
        CreateTicketRequest safetyRequest = new CreateTicketRequest(
                safetyCategory.getId(),
                "Broken gate lock at Hostel Entrance",
                "The electronic latch at South Hostel gate stays unlocked overnight.",
                "South Hostel Gate",
                TicketImpact.MANY,
                TicketUrgency.URGENT
        );

        MvcResult createdResult = mockMvc.perform(post("/api/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(safetyRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.departmentName").value("Campus Safety"))
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createdResult.getResponse().getContentAsString());
        UUID ticketId = UUID.fromString(createdJson.get("id").asText());

        // Student B is completely isolated from Student A's ticket
        mockMvc.perform(get("/api/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(get("/api/tickets/" + ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/tickets/" + ticketId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.UpdateStatusRequest(TicketStatus.CANCELLED, "Not mine"))))
                .andExpect(status().isForbidden());

        // IT Staff cannot access or assign Campus Safety tickets
        mockMvc.perform(get("/api/tickets/" + ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + itStaffToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/tickets/" + ticketId + "/assign")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + itStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.AssignStaffRequest(itStaff.getId(), "Cross-dept"))))
                .andExpect(status().isForbidden());

        // Safety Staff received an unread notification on ticket creation
        MvcResult inboxResult = mockMvc.perform(get("/api/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + safetyStaffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1))
                .andExpect(jsonPath("$.notifications.content", hasSize(1)))
                .andReturn();

        UUID notificationId = UUID.fromString(
                objectMapper.readTree(inboxResult.getResponse().getContentAsString())
                        .get("notifications").get("content").get(0).get("id").asText()
        );

        // Other user cannot mark Safety Staff's notification as read
        mockMvc.perform(patch("/api/notifications/" + notificationId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/notifications/" + notificationId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + safetyStaffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        // Safety Staff assigns ticket to themselves -> transitions SUBMITTED -> ACKNOWLEDGED
        mockMvc.perform(patch("/api/tickets/" + ticketId + "/assign")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + safetyStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.AssignStaffRequest(safetyStaff.getId(), "On site check"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.assignedStaffName").value("Safety Staff"));

        // Invalid workflow jump returns 400 Bad Request
        mockMvc.perform(patch("/api/tickets/" + ticketId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + safetyStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.UpdateStatusRequest(TicketStatus.CLOSED, "Skip"))))
                .andExpect(status().isBadRequest());

        // Student cannot start staff work (ACKNOWLEDGED -> IN_PROGRESS)
        mockMvc.perform(patch("/api/tickets/" + ticketId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.UpdateStatusRequest(TicketStatus.IN_PROGRESS, "Self start"))))
                .andExpect(status().isForbidden());

        // Safety Staff moves ACKNOWLEDGED -> IN_PROGRESS -> RESOLVED
        mockMvc.perform(patch("/api/tickets/" + ticketId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + safetyStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.UpdateStatusRequest(TicketStatus.IN_PROGRESS, "Replacing lock"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(patch("/api/tickets/" + ticketId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + safetyStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.UpdateStatusRequest(TicketStatus.RESOLVED, "Lock replaced"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty());

        // Student A confirms resolution -> CLOSED, then adds comment
        mockMvc.perform(patch("/api/tickets/" + ticketId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.UpdateStatusRequest(TicketStatus.CLOSED, "Confirmed working"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        mockMvc.perform(post("/api/tickets/" + ticketId + "/comments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.AddCommentRequest("Thank you for the fast fix!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.history", hasSize(6)));
    }

    @Test
    void enforcesAnalyticsScopingEmptyNullAverageAndRecurringDetection() throws Exception {
        // Students cannot access analytics
        mockMvc.perform(get("/api/analytics/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isForbidden());

        // Create two Wi-Fi tickets in the same location to trigger recurring issue detection
        for (int i = 1; i <= 2; i++) {
            CreateTicketRequest wifiReq = new CreateTicketRequest(
                    wifiCategory.getId(),
                    "Wi-Fi drops during lab session #" + i,
                    "Students lose connection every 15 minutes during class.",
                    "Block B Lab",
                    TicketImpact.MANY,
                    TicketUrgency.SOON
            );
            mockMvc.perform(post("/api/tickets")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(wifiReq)))
                    .andExpect(status().isCreated());
        }

        // With 0 resolved tickets, averageResolutionHours is null (no fake fallback) and IT Staff sees only IT dept
        mockMvc.perform(get("/api/analytics/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + itStaffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTickets").value(2))
                .andExpect(jsonPath("$.averageResolutionHours").value(nullValue()))
                .andExpect(jsonPath("$.departmentPerformance", hasSize(1)))
                .andExpect(jsonPath("$.departmentPerformance[0].departmentName").value("IT Services"))
                .andExpect(jsonPath("$.recurringIssues", hasSize(1)))
                .andExpect(jsonPath("$.recurringIssues[0].location").value("Block B Lab"))
                .andExpect(jsonPath("$.recurringIssues[0].count").value(2));

        // Admin sees both departments
        mockMvc.perform(get("/api/analytics/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departmentPerformance", hasSize(2)));
    }

    @Test
    void enforcesAdminGovernanceAndAnnouncementPermissions() throws Exception {
        PlatformDtos.CreateAnnouncementRequest notice = new PlatformDtos.CreateAnnouncementRequest(
                "Scheduled Core Network Maintenance",
                "Campus Wi-Fi maintenance will occur on Sunday from 02:00 AM to 04:00 AM.",
                "Maintenance"
        );

        // Student cannot publish announcements
        mockMvc.perform(post("/api/announcements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(notice)))
                .andExpect(status().isForbidden());

        // Admin publishes announcement; student reads it
        mockMvc.perform(post("/api/announcements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(notice)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorName").value("Campus Admin"));

        mockMvc.perform(get("/api/announcements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        // Admin cannot demote themselves
        mockMvc.perform(patch("/api/admin/users/" + admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new PlatformDtos.UpdateUserAccessRequest(UserRole.STUDENT, null, true))))
                .andExpect(status().isBadRequest());
    }
}
