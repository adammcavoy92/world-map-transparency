package maptransparency;
public final class MotionCheck {
    public static void main(String[] args) {
        Motion m=new Motion();
        assert m.sample(0,0,0,65,100)==1;
        for(int i=1;i<=12;i++) m.sample(i,0,i*20000000L,65,100);
        assert Math.abs(m.sample(12,0,250000000,65,100)-.65)<.001;
        for(int i=0;i<12;i++) m.sample(12,0,500000000L+i*20000000L,65,100);
        assert m.sample(12,0,800000000,65,100)==1;
        System.out.println("Movement fade passed");
    }
}
