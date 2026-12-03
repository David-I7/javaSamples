import static java.lang.Integer.parseInt;

public class MultiCatchLab {
    static void main() {
        try{
            int port = parsePort("8080");
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid port: " + e.getMessage());
        }
        try{
            int port = parsePort("ABC");
        }catch (NumberFormatException e) {
            System.out.println("Invalid number: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid port: " + e.getMessage());
        }
        try{
            int port = parsePort("-1");
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid port: " + e.getMessage());
        }
    }

    public static  int parsePort(String raw) throws IllegalArgumentException, NumberFormatException {
        int port = Integer.parseInt(raw);
        if (port < 0 || port > 65535) throw new IllegalArgumentException("Port must be between 0 and 65535");
        return port;
    }
}
