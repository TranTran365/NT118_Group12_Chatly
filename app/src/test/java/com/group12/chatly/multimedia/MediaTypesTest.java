package com.group12.chatly.multimedia;

import com.group12.chatly.data.model.Message;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class MediaTypesTest {
    @Test
    public void galleryOnlyAcceptsImagesAndVideos() {
        assertEquals(Message.TYPE_IMAGE, MediaTypes.typeForMime("image/jpeg"));
        assertEquals(Message.TYPE_VIDEO, MediaTypes.typeForMime("VIDEO/mp4"));
        assertNull(MediaTypes.typeForMime("application/pdf"));
        assertNull(MediaTypes.typeForMime(null));
    }

    @Test
    public void fileNameCannotAddStoragePathSegments() {
        assertEquals("folder_report.pdf", MediaTypes.safeFileName("folder/report.pdf"));
        assertEquals("folder_report.pdf", MediaTypes.safeFileName("folder\\report.pdf"));
        assertEquals("my_file.txt", MediaTypes.safeFileName("my\nfile.txt"));
        assertEquals("attachment", MediaTypes.safeFileName("   "));
        assertEquals("attachment", MediaTypes.safeFileName(null));
    }
}
