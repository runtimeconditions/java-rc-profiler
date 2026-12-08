import io.runtimeconditions.profiler.Cli;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.function.Function;
import java.util.stream.Stream;
import org.graalvm.webimage.api.JS;
import org.graalvm.webimage.api.JSNumber;
import org.graalvm.webimage.api.JSObject;
import org.graalvm.webimage.api.JSString;

/**
 * Spike entry point: exports globalThis.rcProfile({files, args}) to JavaScript. files maps absolute paths to contents as
 * strings with one character per byte; args are the CLI's arguments. Returns {code, stdout, stderr} from the CLI.
 */
public final class WasmMain {
    @JS(args = {"fn"}, value = "globalThis.rcProfile = fn;")
    private static native void export(Function<JSObject, JSObject> fn);

    @JS(args = {"o"}, value = "return Object.keys(o);")
    private static native JSObject keys(JSObject o);

    public static void main(String[] args) {
        // Web Image leaves java.home unset, and javac's Locations builds a path from it when first loaded.
        if (System.getProperty("java.home") == null) {
            System.setProperty("java.home", "/java-home");
        }
        export(WasmMain::profile);
    }

    private static JSObject profile(JSObject request) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8);
        int code;
        try {
            clear(Path.of("/work"));
            JSObject files = request.get("files", JSObject.class);
            JSObject names = keys(files);
            for (int i = 0, n = length(names); i < n; i++) {
                String name = names.get(String.valueOf(i), JSString.class).asString();
                Path path = Path.of(name);
                Files.createDirectories(path.getParent());
                Files.write(path, files.get(name, JSString.class).asString().getBytes(StandardCharsets.ISO_8859_1));
            }
            JSObject list = request.get("args", JSObject.class);
            String[] args = new String[length(list)];
            for (int i = 0; i < args.length; i++) {
                args[i] = list.get(String.valueOf(i), JSString.class).asString();
            }
            code = Cli.run(args, new PrintStream(out, true, StandardCharsets.UTF_8), errStream);
        } catch (Throwable t) {
            t.printStackTrace(errStream);
            code = 70;
        }
        JSObject response = JSObject.create();
        response.set("code", JSNumber.of(code));
        response.set("stdout", JSString.of(out.toString(StandardCharsets.UTF_8)));
        response.set("stderr", JSString.of(err.toString(StandardCharsets.UTF_8)));
        return response;
    }

    private static int length(JSObject array) {
        return array.get("length", JSNumber.class).asInt();
    }

    private static void clear(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        }
    }
}
