import java.io.IOException;

public class FinallyLab {
    public static void main() {
        System.out.println(swallowException());
        System.out.println(overriddenReturn());

        SlientReader reader = new SlientReader();
        reader.load();
    }

    public static int swallowException(){
        try{
            throw new IllegalStateException();
        }finally {
            return 90;
        }
    }

    public static int overriddenReturn(){
        try{
            return 1;
        }finally {
            return 2;
        }
    }
}

interface ReaderBase{
    void load() throws IOException;
}

class SlientReader implements ReaderBase{
    @Override
    public void load() {
        System.out.println("Loading");
    }
}