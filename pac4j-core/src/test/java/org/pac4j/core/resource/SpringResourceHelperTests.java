package org.pac4j.core.resource;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pac4j.core.exception.TechnicalException;
import org.springframework.core.io.UrlResource;

import java.io.FileNotFoundException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class SpringResourceHelperTests {

    @Test
    public void testReadFailureIncludesResourceUrl(@TempDir final Path directory) throws Exception {
        val url = directory.resolve("missing-metadata.xml").toUri().toURL();
        val error = assertThrows(TechnicalException.class, () ->
            SpringResourceHelper.getResourceInputStream(new UrlResource(url), null, null, null, 0, 0));

        assertEquals("Error getting URL resource: " + url, error.getMessage());
        assertInstanceOf(FileNotFoundException.class, error.getCause());
    }
}
