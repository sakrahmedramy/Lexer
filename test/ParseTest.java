import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

public class ParseTest {

    @TempDir
    Path folder;

    private final PrintStream console = System.out;
    private final ByteArrayOutputStream output = new ByteArrayOutputStream();

    // Parse prints the tokens, so the tests catch what it prints
    @BeforeEach
    public void catchOutput(){
        System.setOut(new PrintStream(output, true));
    }

    @AfterEach
    public void restoreOutput(){
        System.setOut(console);
    }

    private String parse(String... lines){
        BlockingQueue<String> queue = new LinkedBlockingQueue<>();
        for(String line : lines){
            queue.add(line);
        }
        new Parse(queue).run();
        return output.toString();
    }

    @Test
    @Timeout(5)
    public void newFileRestartsLineNumbers(){
        String printed = parse(ReadFile.NEW_FILE, "first", "second",
                               ReadFile.NEW_FILE, "third", ReadFile.STOP);

        assertTrue(printed.contains("[IDENTIFIER : 'second' (line 2)]"));
        assertTrue(printed.contains("[IDENTIFIER : 'third' (line 1)]"));
    }

    @Test
    @Timeout(5)
    public void openCommentDoesNotLeakIntoNextFile(){
        String printed = parse(ReadFile.NEW_FILE, "/* never closed", "hidden",
                               ReadFile.NEW_FILE, "visible", ReadFile.STOP);

        assertFalse(printed.contains("hidden"));
        assertTrue(printed.contains("visible"));
    }

    @Test
    @Timeout(5)
    public void lineWithTextStopDoesNotStopTheParser(){
        String printed = parse(ReadFile.NEW_FILE, new String("STOP"), "after", ReadFile.STOP);

        assertTrue(printed.contains("after"));
    }

    // 1000 lines go through a queue of 100, so the reader has to wait for the parser
    @Test
    @Timeout(10)
    public void twoThreadsProcessEveryLineInOrder() throws IOException, InterruptedException {
        StringBuilder text = new StringBuilder();
        for(int i = 1; i <= 1000; i++){
            text.append("x").append(i).append("\n");
        }
        Files.writeString(folder.resolve("Big.txt"), text.toString());

        BlockingQueue<String> queue = new ArrayBlockingQueue<>(100);
        Thread reader = new Thread(new ReadFile(queue, folder.toString()));
        Thread parser = new Thread(new Parse(queue));
        reader.setDaemon(true);
        parser.setDaemon(true);
        reader.start();
        parser.start();
        reader.join();
        parser.join();

        String[] printed = output.toString().split("\\R");
        assertEquals(1001, printed.length); // 1000 tokens + "Done"
        for(int i = 1; i <= 1000; i++){
            assertEquals("[IDENTIFIER : 'x" + i + "' (line " + i + ")]", printed[i - 1]);
        }
        assertEquals("Done", printed[1000]);
    }
}
