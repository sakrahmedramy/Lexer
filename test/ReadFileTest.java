import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ReadFileTest {

    // JUnit makes a new empty folder for every test and deletes it after
    @TempDir
    Path folder;

    // No limit on this queue, so the reader can run without a consumer
    private BlockingQueue<String> read(Path path){
        BlockingQueue<String> queue = new LinkedBlockingQueue<>();
        new ReadFile(queue, path.toString()).run();
        return queue;
    }

    @Test
    public void sendsNewFileThenLinesThenStop() throws IOException {
        Files.writeString(folder.resolve("A.java"), "int a;\nint b;\n");

        BlockingQueue<String> queue = read(folder);

        assertEquals(4, queue.size());
        assertSame(ReadFile.NEW_FILE, queue.poll());
        assertEquals("int a;", queue.poll());
        assertEquals("int b;", queue.poll());
        assertSame(ReadFile.STOP, queue.poll());
    }

    @Test
    public void readsSubfoldersAndIgnoresOtherFileTypes() throws IOException {
        Path sub = Files.createDirectory(folder.resolve("sub"));
        Files.writeString(sub.resolve("B.txt"), "inside");
        Files.writeString(folder.resolve("notes.md"), "ignored");

        BlockingQueue<String> queue = read(folder);

        assertEquals(3, queue.size());
        assertSame(ReadFile.NEW_FILE, queue.poll());
        assertEquals("inside", queue.poll());
        assertSame(ReadFile.STOP, queue.poll());
    }

    @Test
    public void missingFolderStillSendsStop(){
        BlockingQueue<String> queue = read(folder.resolve("missing"));

        assertEquals(1, queue.size());
        assertSame(ReadFile.STOP, queue.poll());
    }

    @Test
    public void lineWithTextStopIsNotTheSignal() throws IOException {
        Files.writeString(folder.resolve("A.txt"), "STOP");

        BlockingQueue<String> queue = read(folder);

        queue.poll(); // NEW_FILE
        String line = queue.poll();
        assertEquals("STOP", line);              // same text
        assertNotSame(ReadFile.STOP, line);      // different object
    }
}
