package com.javarush.jira.bugtracking.attachment;

import com.javarush.jira.AbstractControllerTest;
import com.javarush.jira.common.error.IllegalRequestDataException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithUserDetails;

import java.nio.file.Path;

import static com.javarush.jira.login.internal.web.UserTestData.USER_MAIL;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AttachmentSecurityTest extends AbstractControllerTest {
    @Autowired private JdbcTemplate jdbc;

    @Test
    @WithUserDetails(USER_MAIL)
    void deletionRequiresUploaderAndCurrentMembership() throws Exception {
        jdbc.update("insert into attachment(id, name, file_link, object_id, object_type, user_id) values(77,'sample','unused',1,2,2)");
        perform(get("/api/attachments/for-object").param("objectId","1").param("type","TASK"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("sample"));
        perform(delete("/api/attachments/77")).andExpect(status().isNotFound());
        jdbc.update("update attachment set user_id=1 where id=77");
        jdbc.update("update user_belong set endpoint=current_timestamp where user_id=1 and endpoint is null");
        perform(get("/api/attachments/download/77")).andExpect(status().isNotFound());
        perform(delete("/api/attachments/77")).andExpect(status().isNotFound());
        jdbc.update("insert into user_belong(object_id,object_type,user_id,user_type_code) select project_id,0,1,'project_owner' from task where id=1");
        perform(get("/api/attachments/for-object").param("objectId","1").param("type","TASK"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(77));
    }

    @Test
    @WithUserDetails(USER_MAIL)
    void unsafeUploadNameIsRejected(@TempDir Path directory) throws Exception {
        var file = new MockMultipartFile("file", "../outside.txt", "text/plain", new byte[]{1});
        perform(multipart("/api/attachments").file(file).param("objectId","1").param("type","TASK"))
                .andExpect(status().isUnprocessableEntity());
        assertThrows(IllegalRequestDataException.class, () -> FileUtil.upload(file, directory.toString(), "../outside.txt"));
    }
}
