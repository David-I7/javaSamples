import java.io.IOException;

public class ChainingLab {
    static void main() {
        try {
            loadItemChained("123");
        }catch (InventoryException e){
            System.out.println(e);
            System.out.println(e.getCause());
            e.printStackTrace(System.out);
            System.out.println("-".repeat(80));
        }

        try {
            loadItemBroken("456");
        }catch (InventoryException e){
            System.out.println(e);
            System.out.println(e.getCause());
            e.printStackTrace(System.out);
            System.out.println("-".repeat(80));
        }
    }
    static void readFile(String sku) throws IOException{
        throw new IOException("Disk offline", new IOException("Disk not found"));
    }

    static void loadItemBroken(String sku){
        try{
            readFile(sku);
        } catch (IOException e){
            throw new InventoryException(sku, "load failed: " + e.getMessage());
        }
    }

    static void loadItemChained(String sku){
        try{
            readFile(sku);
        } catch (IOException e){
            throw new InventoryException(sku, "load failed: " + e.getMessage(),e);
        }
    }
}

class InventoryException extends RuntimeException{
    final String sku;

    InventoryException(String sku,String message){
        super(message);
        this.sku = sku;
    }

    InventoryException(String sku,String message, Throwable cause){
        super(message, cause);
        this.sku = sku;
    }
}
