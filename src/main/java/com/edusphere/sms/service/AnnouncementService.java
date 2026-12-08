package com.edusphere.sms.service;

import com.edusphere.sms.model.Announcement;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.AnnouncementRepository;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.repository.StudentRepository;
import com.edusphere.sms.repository.TeacherRepository;
import com.edusphere.sms.service.exception.AuthorizationException;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.ValidationUtil;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.List;

/**
 * Manages targeted announcements/notices filtered by user role, class, or department.
 */
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final ClassSectionRepository classSectionRepository;
    private final AuditLogService auditLogService;

    public AnnouncementService(AnnouncementRepository announcementRepository,
                               StudentRepository studentRepository,
                               TeacherRepository teacherRepository,
                               ClassSectionRepository classSectionRepository,
                               AuditLogService auditLogService) {
        this.announcementRepository = announcementRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.classSectionRepository = classSectionRepository;
        this.auditLogService = auditLogService;
    }

    public List<Announcement> listVisibleForCurrentUser() {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        List<Announcement> all = announcementRepository.findAllSorted();
        if (current.getRole() == Role.ADMIN) {
            return all;
        }
        if (current.getRole() == Role.TEACHER) {
            Teacher teacher = teacherRepository.findByUserId(current.getId()).orElse(null);
            List<ObjectId> myClassIds = teacher != null
                    ? classSectionRepository.findByTeacher(teacher.getId()).stream().map(ClassSection::getId).toList()
                    : List.of();
            return all.stream().filter(a ->
                    "ALL".equalsIgnoreCase(a.getTargetRole())
                            || "TEACHER".equalsIgnoreCase(a.getTargetRole())
                            || (a.getAuthorUserId() != null && a.getAuthorUserId().equals(current.getId()))
                            || (a.getTargetClassId() != null && myClassIds.contains(a.getTargetClassId()))
            ).toList();
        }
        Student self = studentRepository.findByUserId(current.getId()).orElse(null);
        return all.stream().filter(a -> {
            boolean roleMatches = "ALL".equalsIgnoreCase(a.getTargetRole())
                    || "STUDENT".equalsIgnoreCase(a.getTargetRole());
            if (!roleMatches) {
                return false;
            }
            if (a.getTargetClassId() != null && (self == null || !a.getTargetClassId().equals(self.getClassId()))) {
                return false;
            }
            if (a.getTargetDepartmentId() != null && (self == null || !a.getTargetDepartmentId().equals(self.getDepartmentId()))) {
                return false;
            }
            return true;
        }).toList();
    }

    public Announcement postAnnouncement(Announcement announcement) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        User current = SessionManager.getInstance().getCurrentUser();

        String title = ValidationUtil.requireNonBlank(announcement.getTitle(), "Title");
        String content = ValidationUtil.requireNonBlank(announcement.getContent(), "Content");
        String targetRole = ValidationUtil.requireNonBlank(announcement.getTargetRole(), "Target audience").toUpperCase();

        if (current.getRole() == Role.TEACHER) {
            if (announcement.getTargetClassId() == null) {
                throw new ValidationException("Teachers must select a target class for their announcement.");
            }
            Teacher teacher = teacherRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new AuthorizationException("Teacher profile not found."));
            ClassSection cs = classSectionRepository.findById(announcement.getTargetClassId())
                    .orElseThrow(() -> new ValidationException("Target class not found."));
            if (cs.getClassTeacherId() != null && !cs.getClassTeacherId().equals(teacher.getId())) {
                throw new AuthorizationException("You can only post announcements to your assigned classes.");
            }
            targetRole = "STUDENT";
        }

        announcement.setId(new ObjectId());
        announcement.setTitle(title);
        announcement.setContent(content);
        announcement.setTargetRole(targetRole);
        if (announcement.getPriority() == null || announcement.getPriority().isBlank()) {
            announcement.setPriority("NORMAL");
        }
        announcement.setAuthorUserId(current.getId());
        announcement.setAuthorName(current.getFullName());
        announcement.setDemo(SessionManager.getInstance().isDemoSession());
        announcement.setCreatedAt(Instant.now());

        announcementRepository.insert(announcement);
        auditLogService.log("POST_ANNOUNCEMENT", "ANNOUNCEMENTS", title,
                "Target=" + targetRole + ", Priority=" + announcement.getPriority());
        return announcement;
    }

    public void deleteAnnouncement(ObjectId id) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        Announcement existing = announcementRepository.findById(id)
                .orElseThrow(() -> new ValidationException("Announcement not found."));
        User current = SessionManager.getInstance().getCurrentUser();
        if (current.getRole() == Role.TEACHER
                && (existing.getAuthorUserId() == null || !existing.getAuthorUserId().equals(current.getId()))) {
            throw new AuthorizationException("Teachers can only delete their own announcements.");
        }
        announcementRepository.deleteById(id);
        auditLogService.log("DELETE_ANNOUNCEMENT", "ANNOUNCEMENTS", existing.getTitle(), "Deleted announcement");
    }
}
