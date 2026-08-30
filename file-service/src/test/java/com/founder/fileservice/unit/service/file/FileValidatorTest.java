package com.founder.fileservice.unit.service.file;

import com.founder.fileservice.exception.error.profile.FileTooLargeException;
import com.founder.fileservice.exception.error.profile.UnsupportedFileTypeException;
import com.founder.fileservice.properties.S3Properties;
import com.founder.fileservice.service.FileValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileValidatorTest {

    @Mock
    private S3Properties s3Properties;

    @InjectMocks
    private FileValidator fileValidator;

    private void mockMaxSize(long maxSize) {
        S3Properties.Upload upload = mock(S3Properties.Upload.class);
        when(s3Properties.upload()).thenReturn(upload);
        when(upload.maxFileSizeBytes()).thenReturn(maxSize);
    }

    @Test
    void preValidate_validPng_returnsPng() {
        mockMaxSize(5242880L);
        String result = fileValidator.preValidate("image.png", "image/png", 1000);
        assertThat(result).isEqualTo("png");
    }

    @Test
    void preValidate_validJpg_returnsJpg() {
        mockMaxSize(5242880L);
        String result = fileValidator.preValidate("photo.jpg", "image/jpeg", 1000);
        assertThat(result).isEqualTo("jpg");
    }

    @Test
    void preValidate_validJpeg_returnsJpg() {
        mockMaxSize(5242880L);
        String result = fileValidator.preValidate("photo.jpeg", "image/jpeg", 1000);
        assertThat(result).isEqualTo("jpg");
    }

    @Test
    void preValidate_validGif_returnsGifExtension() {
        mockMaxSize(5242880L);
        String result = fileValidator.preValidate("anim.gif", "image/gif", 1000);
        assertThat(result).isEqualTo("gif");
    }

    @Test
    void preValidate_validWebp_returnsWebp() {
        mockMaxSize(5242880L);
        String result = fileValidator.preValidate("image.webp", "image/webp", 1000);
        assertThat(result).isEqualTo("webp");
    }

    @Test
    void preValidate_invalidExtension_throwsUnsupportedFileType() {
        assertThatThrownBy(() -> fileValidator.preValidate("malware.exe", "image/png", 1000))
                .isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    void preValidate_invalidMimeType_throwsUnsupportedFileType() {
        assertThatThrownBy(() -> fileValidator.preValidate("file.png", "application/x-msdownload", 1000))
                .isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    void preValidate_extensionMimeTypeMismatch_throwsUnsupportedFileType() {
        assertThatThrownBy(() -> fileValidator.preValidate("image.pdf", "image/png", 1000))
                .isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    void preValidate_nullFileName_throwsUnsupportedFileType() {
        assertThatThrownBy(() -> fileValidator.preValidate(null, "image/png", 1000))
                .isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    void preValidate_nullContentType_throwsUnsupportedFileType() {
        assertThatThrownBy(() -> fileValidator.preValidate("file.png", null, 1000))
                .isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    void preValidate_exceedsMaxSize_throwsFileTooLarge() {
        mockMaxSize(5242880L);
        assertThatThrownBy(() -> fileValidator.preValidate("big.png", "image/png", 5242881L))
                .isInstanceOf(FileTooLargeException.class);
    }

    @Test
    void preValidateProfilePicture_validPng_returnsPng() {
        mockMaxSize(5242880L);
        String result = fileValidator.preValidateProfilePicture("pp.png", "image/png", 1000);
        assertThat(result).isEqualTo("png");
    }

    @Test
    void preValidateProfilePicture_validJpeg_returnsJpg() {
        mockMaxSize(5242880L);
        String result = fileValidator.preValidateProfilePicture("pp.jpg", "image/jpeg", 1000);
        assertThat(result).isEqualTo("jpg");
    }

    @Test
    void preValidateProfilePicture_validGif_returnsGif() {
        mockMaxSize(5242880L);
        String result = fileValidator.preValidateProfilePicture("pp.gif", "image/gif", 1000);
        assertThat(result).isEqualTo("gif");
    }

    @Test
    void preValidateProfilePicture_validWebp_returnsWebp() {
        mockMaxSize(5242880L);
        String result = fileValidator.preValidateProfilePicture("pp.webp", "image/webp", 1000);
        assertThat(result).isEqualTo("webp");
    }

    @Test
    void preValidateProfilePicture_nonImagePdf_throwsUnsupportedFileType() {
        assertThatThrownBy(() -> fileValidator.preValidateProfilePicture("doc.pdf", "application/pdf", 1000))
                .isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    void preValidateProfilePicture_nonImageCsv_throwsUnsupportedFileType() {
        assertThatThrownBy(() -> fileValidator.preValidateProfilePicture("data.csv", "text/csv", 1000))
                .isInstanceOf(UnsupportedFileTypeException.class);
    }
}
