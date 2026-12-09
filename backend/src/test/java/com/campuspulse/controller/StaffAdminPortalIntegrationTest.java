package com.campuspulse.controller;

import com.campuspulse.dto.CategoryDto;
import com.campuspulse.dto.CreateTicketRequest;
import com.campuspulse.dto.DepartmentDto;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.dto.TicketActionDtos;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.TicketCategory;
import com.campuspulse.entity.TicketImpact;
import com.campuspulse.entity.TicketPriority;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.entity.TicketUrgency;
import com.campuspulse.entity.UserRole;
import com.campuspulse.repository.AdminAuditLogRepository;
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

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StaffAdminPortalIntegrationTest {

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

    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    private Department itDept;
    private Department facilitiesDept;
    private TicketCategory wifiCategory;
    private TicketCategory lightingCategory;

    private AppUser studentOne;
    private AppUser studentTwo;
    private AppUser staffUser;
    private AppUser adminUser;

    private String studentOneToken;
    private String studentTwoToken;
    private String staffToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        adminAuditLogRepository.deleteAll();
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

        itDept = departmentRepository.save(new Department("IT Services", "it-services", "Campus Wi-Fi and systems"));
        facilitiesDept = departmentRepository.save(new Department("Facilities Management", "facilities", "Buildings and utilities"));

        wifiCategory = categoryRepository.save(new TicketCategory("IT & Wi-Fi", "it-wifi", itDept));
        lightingCategory = categoryRepository.save(new TicketCategory("Electrical & Lighting", "electrical-lighting", facilitiesDept));

        String encoded = passwordEncoder.encode("CampusPass1");

        studentOne = new AppUser("Student One", "student1@university.edu", encoded, UserRole.STUDENT, null);
        studentOne.setEmailVerified(true);
        studentOne = userRepository.save(studentOne);

        studentTwo = new AppUser("Student Two", "student2@outlook.com", encoded, UserRole.STUDENT, null);
        studentTwo.setEmailVerified(true);
        studentTwo = userRepository.save(studentTwo);

        staffUser = new AppUser("Operations Staff", "staff@university.edu", encoded, UserRole.STAFF, itDept);
        staffUser.setEmailVerified(true);
        staffUser = userRepository.save(staffUser);

        adminUser = new AppUser("Chief Admin", "admin@university.edu", encoded, UserRole.ADMIN, null);
        adminUser.setEmailVerified(true);
        adminUser = userRepository.save(adminUser);

        studentOneToken = jwtService.generateToken(new UserPrincipal(studentOne)).token();
        studentTwoToken = jwtService.generateToken(new UserPrincipal(studentTwo)).token();
        staffToken = jwtService.generateToken(new UserPrincipal(staffUser)).token();
        adminToken = jwtService.generateToken(new UserPrincipal(adminUser)).token();
    }

    @Test
    void studentBlockedFromAllAdministrativeAndPortalEndpoints() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentOneToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentOneToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentOneToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlatformDtos.CreateUserRequest(
                                "Hack Staff", "hack@university.edu", "SecurePass1", UserRole.STAFF, null))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/admin/users/" + studentTwo.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new PlatformDtos.UpdateUserAccessRequest(UserRole.ADMIN, null, true))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/departments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DepartmentDto.CreateRequest("Dining", "dining", "Campus dining"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tickets/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentOneToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void preventsPrivilegeEscalationViaRegistrationAndBlocksStaffFromRoleMutations() throws Exception {
        // Attempt to inject role=ADMIN or role=STAFF into registration payload; backend ignores and always assigns STUDENT
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Self Promoter",
                                "email", "promoter@gmail.com",
                                "password", "CampusPass1",
                                "role", "ADMIN"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("STUDENT"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Staff Wannabe",
                                "email", "staffwannabe@outlook.com",
                                "password", "CampusPass1",
                                "role", "STAFF"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("STUDENT"));

        // Staff member cannot create staff, admin, or student accounts via /api/admin/users (403 Forbidden)
        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlatformDtos.CreateUserRequest(
                                "Unauthorized Staff", "unauth@university.edu", "SecurePass1", UserRole.STAFF, null))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlatformDtos.CreateUserRequest(
                                "Unauthorized Student", "unauthstu@university.edu", "SecurePass1", UserRole.STUDENT, null))))
                .andExpect(status().isForbidden());

        // Staff member cannot promote self to ADMIN, promote a student to STAFF, or deactivate an ADMIN (403 Forbidden)
        mockMvc.perform(patch("/api/admin/users/" + staffUser.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new PlatformDtos.UpdateUserAccessRequest(UserRole.ADMIN, null, true))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/admin/users/" + studentOne.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new PlatformDtos.UpdateUserAccessRequest(UserRole.STAFF, itDept.getId(), true))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/admin/users/" + adminUser.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new PlatformDtos.UpdateUserAccessRequest(UserRole.STUDENT, null, false))))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffCanManageMultiStudentTicketsNoticesDepartmentsAnalyticsAndExportCsv() throws Exception {
        // Two different students create tickets in different departments
        MvcResult t1Res = mockMvc.perform(post("/api/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateTicketRequest(
                                wifiCategory.getId(),
                                "Dorm Wi-Fi Offline",
                                "Room 301 cannot connect to wireless network.",
                                "North Hall 301",
                                TicketImpact.SMALL_GROUP,
                                TicketUrgency.SOON
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        MvcResult t2Res = mockMvc.perform(post("/api/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentTwoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateTicketRequest(
                                lightingCategory.getId(),
                                "=cmd|' /C calc'!A0 Flickering Corridor Lights",
                                "Second floor corridor lights keep flickering.",
                                "Science Wing",
                                TicketImpact.MANY,
                                TicketUrgency.URGENT
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        UUID ticket1Id = UUID.fromString(objectMapper.readTree(t1Res.getResponse().getContentAsString()).get("id").asText());
        UUID ticket2Id = UUID.fromString(objectMapper.readTree(t2Res.getResponse().getContentAsString()).get("id").asText());

        // Staff views dashboard stats & all users
        mockMvc.perform(get("/api/admin/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(4))
                .andExpect(jsonPath("$.totalStudents").value(2))
                .andExpect(jsonPath("$.totalTickets").value(2))
                .andExpect(jsonPath("$.recentTickets", hasSize(2)));

        mockMvc.perform(get("/api/admin/users?role=STUDENT")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));

        // Staff can triage priority & reassign department on Student Two's Facilities ticket
        mockMvc.perform(patch("/api/tickets/" + ticket2Id + "/triage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TicketActionDtos.TriageTicketRequest(
                                TicketPriority.CRITICAL,
                                itDept.getId(),
                                null,
                                "Escalated to critical"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.departmentName").value("IT Services"));

        // Staff assigns and resolves tickets from multiple students
        mockMvc.perform(patch("/api/tickets/" + ticket1Id + "/assign")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.AssignStaffRequest(staffUser.getId(), "Picking up"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));

        mockMvc.perform(patch("/api/tickets/" + ticket1Id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.UpdateStatusRequest(TicketStatus.IN_PROGRESS, "Replacing AP"))))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/tickets/" + ticket1Id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.UpdateStatusRequest(TicketStatus.RESOLVED, "AP replaced"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        // Regression check: STAFF must NOT be allowed to close a RESOLVED ticket (403 Forbidden), whereas ADMIN can
        mockMvc.perform(patch("/api/tickets/" + ticket1Id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.UpdateStatusRequest(TicketStatus.CLOSED, "Staff attempt close"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/tickets/" + ticket1Id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TicketActionDtos.UpdateStatusRequest(TicketStatus.CLOSED, "Admin verified closure"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        assertThat(adminAuditLogRepository.findAll())
                .anyMatch(log -> "UPDATE_TICKET_STATUS".equals(log.getAction())
                        && log.getDetails().contains("RESOLVED -> CLOSED"));

        // Staff manages notices (create & delete)
        MvcResult noticeRes = mockMvc.perform(post("/api/announcements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlatformDtos.CreateAnnouncementRequest(
                                "Campus Power Maintenance",
                                "Backup generators will be tested Saturday morning at 07:00.",
                                "Maintenance"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID noticeId = UUID.fromString(objectMapper.readTree(noticeRes.getResponse().getContentAsString()).get("id").asText());

        // Staff creates department & category
        MvcResult deptRes = mockMvc.perform(post("/api/admin/departments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DepartmentDto.CreateRequest("Dining Services", "dining-services", "Dining halls"))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID diningDeptId = UUID.fromString(objectMapper.readTree(deptRes.getResponse().getContentAsString()).get("id").asText());

        mockMvc.perform(post("/api/admin/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryDto.CreateRequest("Meal Plan & Dining", "meal-plan", diningDeptId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentName").value("Dining Services"));

        // Staff deletes notice
        mockMvc.perform(delete("/api/announcements/" + noticeId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNoContent());

        // Staff exports CSV (verifies CSV formula injection is neutralized with leading apostrophe)
        MvcResult csvRes = mockMvc.perform(get("/api/tickets/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("campuspulse-tickets.csv")))
                .andReturn();
        String csvBody = csvRes.getResponse().getContentAsString();
        assertThat(csvBody).contains("\"'=cmd");
        assertThat(csvBody).contains("Dorm Wi-Fi Offline");

        // Verify persistent audit logs were written
        mockMvc.perform(get("/api/admin/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.action == 'TRIAGE_TICKET')]").isNotEmpty())
                .andExpect(jsonPath("$.content[?(@.action == 'CREATE_DEPARTMENT')]").isNotEmpty())
                .andExpect(jsonPath("$.content[?(@.action == 'CREATE_ANNOUNCEMENT')]").isNotEmpty());
    }

    @Test
    void adminCreatesStaffPromotesUsersAndRevokesAccessImmediatelyInvalidatingActiveJwt() throws Exception {
        // Admin provisions a new staff member
        MvcResult createdRes = mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlatformDtos.CreateUserRequest(
                                "New Staff Member",
                                "newstaff@university.edu",
                                "CampusPass1",
                                UserRole.STAFF,
                                facilitiesDept.getId()
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STAFF"))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createdRes.getResponse().getContentAsString());
        UUID newStaffId = UUID.fromString(createdJson.get("id").asText());

        // New staff logs in and obtains active JWT
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "newstaff@university.edu",
                                "password", "CampusPass1"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String activeJwt = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("accessToken").asText();

        // New staff can access admin dashboard while authorized
        mockMvc.perform(get("/api/admin/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + activeJwt))
                .andExpect(status().isOk());

        // Admin revokes staff access by demoting back to STUDENT
        mockMvc.perform(patch("/api/admin/users/" + newStaffId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new PlatformDtos.UpdateUserAccessRequest(UserRole.STUDENT, null, true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STUDENT"));

        // Existing JWT held by revoked staff MUST immediately fail (401 Unauthorized via tokenVersion increment)
        mockMvc.perform(get("/api/admin/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + activeJwt))
                .andExpect(status().isUnauthorized());

        // Audit log records both CREATE_USER and REVOKE_STAFF_ACCESS
        mockMvc.perform(get("/api/admin/audit-logs?action=REVOKE_STAFF_ACCESS")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));
    }
}
