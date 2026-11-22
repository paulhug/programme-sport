import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Reproduce only the host filesystem primitive; no application storage or durability claim. */
class DirectoryForceProbe {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("e27-directory-force-probe-");
        Path file = root.resolve("synthetic.txt");
        try {
            Files.writeString(file, "SYNTHETIC");
            try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
                channel.force(true);
                System.out.println("REGULAR_FILE_FORCE=PASS");
            }
            try (FileChannel channel = FileChannel.open(root, StandardOpenOption.READ)) {
                channel.force(true);
                System.out.println("DIRECTORY_FORCE=PASS");
            } catch (Exception failure) {
                System.out.println("DIRECTORY_FORCE=" + failure.getClass().getName());
                failure.printStackTrace(System.out);
            }
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(root);
        }
    }
}
