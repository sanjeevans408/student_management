package com.edusphere.sms.service;

import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.LearnVideo;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.repository.LearnVideoRepository;
import com.edusphere.sms.repository.StudentRepository;
import com.edusphere.sms.repository.TeacherRepository;
import com.edusphere.sms.service.exception.AuthorizationException;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.ValidationUtil;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.List;

/**
 * Manages subject/class learning videos posted by Teachers and Admins for Students.
 */
public class LearnVideoService {

    private final LearnVideoRepository learnVideoRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final ClassSectionRepository classSectionRepository;
    private final AuditLogService auditLogService;

    public LearnVideoService(LearnVideoRepository learnVideoRepository,
                             TeacherRepository teacherRepository,
                             StudentRepository studentRepository,
                             ClassSectionRepository classSectionRepository,
                             AuditLogService auditLogService) {
        this.learnVideoRepository = learnVideoRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.classSectionRepository = classSectionRepository;
        this.auditLogService = auditLogService;
    }

    public List<LearnVideo> listVisibleForCurrentUser(ObjectId subjectId, String searchQuery) {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        List<LearnVideo> base;

        if (current.getRole() == Role.ADMIN) {
            base = learnVideoRepository.findAllSorted();
        } else if (current.getRole() == Role.TEACHER) {
            Teacher teacher = teacherRepository.findByUserId(current.getId()).orElse(null);
            List<ObjectId> classIds = teacher != null
                    ? classSectionRepository.findByTeacher(teacher.getId()).stream().map(ClassSection::getId).toList()
                    : List.of();
            base = learnVideoRepository.findAllSorted().stream()
                    .filter(v -> (teacher != null && teacher.getId().equals(v.getTeacherId()))
                            || (v.getClassId() != null && classIds.contains(v.getClassId())))
                    .toList();
        } else {
            Student self = studentRepository.findByUserId(current.getId()).orElse(null);
            ObjectId stuClassId = self != null ? self.getClassId() : null;
            base = learnVideoRepository.findAllSorted().stream()
                    .filter(v -> v.getClassId() == null || v.getClassId().equals(stuClassId))
                    .toList();
        }

        String q = searchQuery != null ? searchQuery.trim().toLowerCase() : "";
        return base.stream()
                .filter(v -> subjectId == null || subjectId.equals(v.getSubjectId()))
                .filter(v -> q.isEmpty()
                        || (v.getTitle() != null && v.getTitle().toLowerCase().contains(q))
                        || (v.getDescription() != null && v.getDescription().toLowerCase().contains(q))
                        || (v.getTeacherName() != null && v.getTeacherName().toLowerCase().contains(q)))
                .toList();
    }

    public LearnVideo saveVideo(LearnVideo video) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        User current = SessionManager.getInstance().getCurrentUser();

        String title = ValidationUtil.requireNonBlank(video.getTitle(), "Video title");
        String url = ValidationUtil.requireNonBlank(video.getVideoUrl(), "Video URL or file path");
        if (video.getSubjectId() == null) {
            throw new ValidationException("Subject is required.");
        }
        ValidationUtil.requireRange(video.getDurationMinutes(), 1, 600, "Duration (minutes)");

        if (current.getRole() == Role.TEACHER) {
            Teacher teacher = teacherRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new AuthorizationException("Teacher profile not found."));
            if (video.getClassId() != null) {
                ClassSection cs = classSectionRepository.findById(video.getClassId())
                        .orElseThrow(() -> new ValidationException("Class not found."));
                if (cs.getClassTeacherId() != null && !cs.getClassTeacherId().equals(teacher.getId())) {
                    throw new AuthorizationException("You can only publish learning videos to your assigned classes.");
                }
            }
            video.setTeacherId(teacher.getId());
            video.setTeacherName(teacher.getFullName());
        } else if (video.getTeacherName() == null || video.getTeacherName().isBlank()) {
            video.setTeacherName(current.getFullName());
        }

        video.setTitle(title);
        video.setVideoUrl(url);
        if (video.getDescription() == null) {
            video.setDescription("");
        }

        if (video.getId() == null) {
            video.setId(new ObjectId());
            video.setDemo(SessionManager.getInstance().isDemoSession());
            video.setCreatedAt(Instant.now());
            learnVideoRepository.insert(video);
            auditLogService.log("ADD_LEARN_VIDEO", "LEARN_VIDEOS", title, "Published video: " + url);
        } else {
            learnVideoRepository.replace(video.getId(), video);
            auditLogService.log("UPDATE_LEARN_VIDEO", "LEARN_VIDEOS", title, "Updated video: " + url);
        }
        return video;
    }

    public void deleteVideo(ObjectId id) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        LearnVideo existing = learnVideoRepository.findById(id)
                .orElseThrow(() -> new ValidationException("Video not found."));
        User current = SessionManager.getInstance().getCurrentUser();
        if (current.getRole() == Role.TEACHER) {
            Teacher teacher = teacherRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new AuthorizationException("Teacher profile not found."));
            if (existing.getTeacherId() != null && !existing.getTeacherId().equals(teacher.getId())) {
                throw new AuthorizationException("Teachers can only delete their own learning videos.");
            }
        }
        learnVideoRepository.deleteById(id);
        auditLogService.log("DELETE_LEARN_VIDEO", "LEARN_VIDEOS", existing.getTitle(), "Deleted video");
    }
}
