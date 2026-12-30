package maptransparency;
final class Motion {
    private int x,y;
    private boolean known;
    private long changed;
    private float alpha = 1;
    float sample(int nx, int ny, long now, int moving, int still) {
        if (!known) changed = now - 200_000_000L;
        else if (nx != x || ny != y) changed = now;
        known = true;
        x = nx;
        y = ny;
        int pct = now - changed < 140_000_000L ? moving : still;
        float target = Math.max(10,Math.min(100,pct))/100f;
        alpha += Math.max(-0.05f,Math.min(0.05f,target-alpha));
        return alpha;
    }
    void reset() { known=false; alpha=1; }
}
