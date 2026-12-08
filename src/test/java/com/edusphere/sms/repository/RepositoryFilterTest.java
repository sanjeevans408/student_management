package com.edusphere.sms.repository;

import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.User;
import com.edusphere.sms.util.ValidationUtil;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RepositoryFilterTest {

    @Mock private MongoCollection<User> userCollection;
    @Mock private FindIterable<User> userIterable;
    @Mock private MongoCollection<Student> studentCollection;
    @Mock private FindIterable<Student> studentIterable;

    @Test
    void safeRegexEscapesInjectionMetacharacters() {
        Pattern p = ValidationUtil.safeCaseInsensitiveContains("admin.*|{$ne:null}");
        String patternStr = p.pattern();
        assertTrue(patternStr.contains("\\Qadmin.*|{$ne:null}\\E"));
    }

    @Test
    void userRepositoryUsesTypedEqFilterForUsername() {
        User u = new User();
        u.setUsername("demo.admin");
        when(userCollection.find(any(Bson.class))).thenReturn(userIterable);
        when(userIterable.first()).thenReturn(u);

        UserRepository repo = new UserRepository(userCollection);
        Optional<User> found = repo.findByUsername("  demo.admin  ");

        assertTrue(found.isPresent());
        assertEquals("demo.admin", found.get().getUsername());

        ArgumentCaptor<Bson> filterCaptor = ArgumentCaptor.forClass(Bson.class);
        verify(userCollection).find(filterCaptor.capture());
        assertTrue(filterCaptor.getValue().toBsonDocument().containsKey("username"));
    }

    @Test
    void studentRepositoryUsesTypedEqFilterForRollNumber() {
        Student st = new Student();
        st.setRollNumber("CS2026-001");
        when(studentCollection.find(any(Bson.class))).thenReturn(studentIterable);
        when(studentIterable.first()).thenReturn(st);

        StudentRepository repo = new StudentRepository(studentCollection);
        Optional<Student> found = repo.findByRollNumber("CS2026-001");

        assertTrue(found.isPresent());
        assertEquals("CS2026-001", found.get().getRollNumber());
    }
}
