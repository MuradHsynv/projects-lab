package webhooks;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DemoTest {

    @Test
    void printsTheOutputShownInTheReadme() throws Exception {
        var out = new ByteArrayOutputStream();

        Demo.run(new PrintStream(out));

        String output = out.toString().replace("\r\n", "\n");
        assertTrue(Files.readString(Path.of("README.md")).contains(output), output);
    }
}
