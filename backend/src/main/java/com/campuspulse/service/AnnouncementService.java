package com.campuspulse.service;

import com.campuspulse.dto.PagedResponse;
import com.campuspulse.dto.PlatformDtos;
import com.campuspulse.entity.Announcement;
import com.campuspulse.entity.AppUser;
import com.campuspulse.exception.ResourceNotFoundException;
import com.campuspulse.mapper.PlatformMapper;
import com.campuspulse.repository.AnnouncementRepository;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;
    private final AppUserRepository userRepository;
    private final PlatformMapper platformMapper;

    public AnnouncementService(
            AnnouncementRepository announcementRepository,
            AppUserRepository userRepository,
            PlatformMapper platformMapper
    ) {
        this.announcementRepository = announcementRepository;
        this.userRepository = userRepository;
        this.platformMapper = platformMapper;
    }

    @Transactional(readOnly = true)
    public PagedResponse<PlatformDtos.AnnouncementResponse> listAnnouncements(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);
        Page<Announcement> result = announcementRepository.findAllByOrderByPublishedAtDesc(
                PageRequest.of(safePage, safeSize)
        );
        return PagedResponse.from(result.map(platformMapper::toAnnouncementResponse));
    }

    @Transactional
    public PlatformDtos.AnnouncementResponse createAnnouncement(
            PlatformDtos.CreateAnnouncementRequest request,
            UserPrincipal principal
    ) {
        AppUser author = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated author not found"));

        Announcement announcement = new Announcement(
                request.title().trim(),
                request.content().trim(),
                request.category().trim(),
                author
        );
        Announcement saved = announcementRepository.save(announcement);
        return platformMapper.toAnnouncementResponse(saved);
    }
}
