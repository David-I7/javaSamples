public class BridgeLab {
    static void main() {
        StringBox box = new StringBox("  Hello World  ");
        Box raw = box;
        try{
            raw.set(10);
        }catch (ClassCastException e){
            System.out.println(e.getMessage());
        }
    }

    static class Box<T>{
        private T value;

        public Box(T value){
            this.value = value;
        }

        public void set(T value){
            this.value = value;
        }

        public T get(){
            return value;
        }
    }

    static class StringBox extends Box<String>{

        public StringBox(String value) {
            super(value.trim());
        }

        @Override
        public void set(String value) {
            super.set(value.trim());
        }
    }
}
