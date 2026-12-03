import java.io.IOException;

public class SuppressedLab {
    public static void main(String[] args) {
        try{
            runManual();
        } catch (Exception e) {
            System.out.println(e);
            System.out.println(e.getSuppressed().length);
        }
        try{
            runTryWithResources();
        } catch (Exception e) {
            System.out.println(e);
            for (Throwable t : e.getSuppressed()) System.out.println(t);
        }
    }

    static void runManual() throws Exception {
        var r = new TrackedResource("manual", true, true);
        try {
            r.use();
        } finally{
            r.close();
        }
    }

    static void runTryWithResources() throws Exception {
        try (var first = new TrackedResource("first", true, true);
        var second = new TrackedResource("second", false, true);){
            first.use();
        }
    }
}

class TrackedResource implements AutoCloseable{

    private String name;
    private boolean failOnUse;
    private boolean failOnClose;

    public TrackedResource(String name, boolean failOnUse, boolean failOnClose) {
        this.failOnClose = failOnClose;
        this.failOnUse = failOnUse;
        this.name = name;
    }

    @Override
    public void close() throws Exception {
        if (failOnClose){
            throw new IOException("close failed " + name);
        }
        System.out.println("Closing " + name);
    }

    public void use() throws IllegalStateException {
        if (failOnUse){
            throw new IllegalStateException("use failed " + name);
        }
        System.out.println("Using " + name);
    }
}
