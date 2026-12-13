package tech.pedronhamirre.fileapi.dto;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class FileResponseTest {

    @ParameterizedTest
    @CsvSource({
            "0, 0 B",
            "1023, 1023 B",
            "1024, 1.0 KB",
            "1572864, 1.5 MB",
            "5368709120, 5.0 GB"
    })
    void formatsSizesForPeople(long bytes, String expected) {
        assertThat(FileResponse.readableSize(bytes)).isEqualTo(expected);
    }
}
