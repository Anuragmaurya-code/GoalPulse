package dev.goalpulse;

/** Angular hood and steel mask emblem. The eye lights and metal facets follow the remaining work. */
final class Mask {
    private final WidgetArt.Surface out;
    private final float x, y, scale;
    private final int mode;
    private Mask(WidgetArt.Surface s, float width, float size, int mode) {
        out=s;
        scale=size/240;
        x=width-size;
        y=300-size*1.075f;
        this.mode=mode;
    }
    static void draw(WidgetArt.Surface s,float width,float size,int face,int tint) {
        new Mask(s,width,size,face).draw(tint);
    }
    private void shape(int color,float... p) {
        for(int i=0;i<p.length;i+=2) {
            p[i]=x+p[i]*scale;
            p[i+1]=y+p[i+1]*scale;
        }
        out.poly(color,p);
    }
    private void detail(int color,float dx,float dy,float r) {
        out.disc(x+dx*scale,y+dy*scale,r*scale,color);
    }

    private void draw(int tint) {
        final int black=0xff030b08;
        final int steel=0xff829693;
        final boolean clear=mode>=WidgetState.CALM;
        final boolean late=!clear && mode>=10;
        int emerald = clear?0xff174431:0xff06612d + (mode%5)*0x00000502;
        // Cloak silhouette, angular fabric folds and deep shadow around the face.
        shape(0xff092618, -8,278,2,202,14,106,41,54,75,19,118,8,167,24,202,68,230,127,244,199,255,289);
        shape(emerald,0,257,16,111,43,55,79,20,119,8,95,24,55,68,40,107,30,169);
        shape(0xff35c45f,16,111,43,55,79,20,119,8,82,24,48,59);
        shape(0xff0f7e3b,91,25,121,10,168,25,195,61,154,36,126,29);
        shape(0xff10a74f,117,11,129,12,166,24,174,33,146,23);
        shape(0xff0d532b,169,31,202,68,229,129,238,195,212,148,196,84);
        shape(black,23,208,47,91,82,45,119,30,164,48,190,79,217,191,174,251,85,251);
        shape(0xff176f36,28,148,43,84,75,39,117,20,77,52,51,87);
        shape(0xff1ca54b,23,167,43,90,40,111);
        shape(0xff123f27,144,39,175,55,195,98,176,75);
        // Panelled faceplate and deep eye recesses.
        shape(0xff172826,56,98,83,65,119,53,164,72,181,99,174,182,148,213,119,227,88,209,64,180);
        shape(0xff657972,57,100,83,66,119,54,163,74,178,102,149,89,119,84,85,89);
        shape(0xffe7efe4,59,98,83,66,119,54,99,66,79,88);
        shape(0xff92a59e,81,88,106,67,117,61,117,80);
        shape(0xff364840,123,57,162,74,177,101,146,86,122,79);
        shape(0xffd6e5db,83,89,115,80,147,86,119,84);
        shape(black,57,99,83,91,119,106,150,90,181,98,171,132,148,144,118,134,88,143,64,128);
        shape(0xffa6b5ad,60,96,84,89,114,105,109,112,76,99);
        shape(0xff687770,125,106,151,89,178,98,154,99,129,113);
        int light=clear?0xff8fc9b0:late?0xffff662f:tint;
        int dy=clear?3:mode%3;
        shape(light,73,111+dy,84,110+dy,105,119,85,118);
        shape(light,134,119,153,110+dy,165,111+dy,153,118);
        if (!clear) {
            detail(0xfff6ffee,86,114+dy,2.9f);
            detail(0xfff6ffee,151,114+dy,2.9f);
        }
        // Cheek bevels, nose, jaw and five dark vents.
        shape(steel,57,112,68,128,89,136,104,130,101,146,83,164,65,150);
        shape(0xffd9e2d9,58,112,66,131,93,141,82,151,63,139);
        shape(0xff40534c,65,146,88,163,87,190,68,173);
        shape(0xff9fafa6,65,149,74,156,77,175,89,197,68,173);
        shape(0xff44554f,137,132,150,136,166,127,180,111,175,149,154,165,137,148);
        shape(0xff9ba9a3,151,137,166,129,178,114,171,136,143,146);
        shape(0xff52645e,175,148,170,176,151,195,152,165);
        shape(0xffadbbb3,108,106,118,99,129,107,137,149,119,157,100,148);
        shape(0xffe6eee5,109,107,118,100,115,141,101,147);
        shape(0xff3e4e48,120,101,130,111,136,148,118,141);
        shape(black,100,147,116,140,136,148,119,153);
        shape(steel,90,165,104,151,119,158,134,151,149,165,146,197,119,219,92,199);
        shape(0xffcfdbd1,89,166,102,153,106,157,97,168,98,192,117,207,119,219,92,199);
        shape(0xff394942,141,158,150,166,148,198,119,219,120,205,140,192);
        shape(0xff0b1714,98,168,119,162,141,168,140,190,119,197,98,190);
        for(int i=0;i<6;i++) {
            int k=100+i*7;
            int v=Math.abs(5-2*i);
            shape(i<3?0xff9eb1a6:0xff566d65,k,165+v,k+3,165+v,k+3,196-v,k,196-v);
        }
        for(int[] pin:new int[][]{{78,81},{157,81},{70,141},{163,141},{83,177},{159,177},{119,205}}) {
            detail(black,pin[0],pin[1],3.5f);
            detail(0xffacbbb1,pin[0]-1,pin[1]-1,2.1f);
        }
        // Overlapping cape panels frame the mask, leaving text unobstructed.
        shape(0xff0d4126,-9,284,6,217,34,162,51,125,40,181,74,227,137,267);
        shape(0xff137e3e,-12,278,2,226,31,176,49,139,24,213);
        shape(emerald,13,250,36,198,77,239,108,260,44,231);
        shape(0xff0e4629,109,266,168,224,205,143,235,187,249,263);
        shape(0xff127b3b,133,253,181,216,204,154,199,205);
        shape(0xff23ae5a,165,230,186,206,203,158,190,208);
        if(!clear) {
            int shine = mode%2==0?0x35ffffff:0x13ffffff;
            shape(shine,63,97,83,68,107,60,74,98);
        }
    }
}
