package dev.goalpulse;

/** Twelve static comic panels. Coordinates use a square 240-unit stage, including the props. */
final class Mask {
    private static final int DARK=0xff04100d, WHITE=0xfff0fff5, METAL=0xff97afa9,
            GOLD=0xffffbc32, LEMON=0xffffef92, INK=0xff090e16, JADE=0xff078d50;
    private final WidgetArt.Surface out;
    private final float x,y,unit;
    private final int mode,tint;
    private float dx=120,dy=120,c=1,s=0,zoom=1;

    private Mask(WidgetArt.Surface canvas,float width,float size,int mood) {
        out=canvas;
        unit=size/240;
        x=width-size;
        y=300-size;
        mode=mood;
        tint=Doom.COLORS[mood];
    }
    static void draw(WidgetArt.Surface canvas,float w,float size,int mood) {
        new Mask(canvas,w,size,mood).paint();
    }

    // Rotate and move the head independently of the shoulders and foreground.
    private void pose(float cx,float cy,float z,int degrees) {
        zoom=z;
        dx=cx; dy=cy;
        c=(float)Math.cos(Math.toRadians(degrees))*z;
        s=(float)Math.sin(Math.toRadians(degrees))*z;
    }
    private float px(float a,float b) { return x+unit*(dx+(a-120)*c-(b-120)*s); }
    private float py(float a,float b) { return y+unit*(dy+(b-120)*c+(a-120)*s); }
    private void shape(int color,float... p) {
        for (int i=0;i<p.length;i+=2) {
            float a=p[i],b=p[i+1];
            p[i]=px(a,b); p[i+1]=py(a,b);
        }
        out.poly(color,p);
    }
    private void detail(int color,float a,float b,float r) {
        out.disc(px(a,b),py(a,b),r*unit*zoom,color);
    }
    private void line(int color,float stroke,float... pts) {
        for (int i=0;i<pts.length-2;i+=2) {
            float x0=px(pts[i],pts[i+1]),y0=py(pts[i],pts[i+1]);
            out.line(x0,y0,px(pts[i+2],pts[i+3])-x0,py(pts[i+2],pts[i+3])-y0,stroke*unit*zoom,color);
        }
    }
    private void star(float a,float b,float r,int col) {
        shape(col,a,b-r*1.25f,a+r*.28f,b-r*.22f,a+r,b,a+r*.26f,b+r*.21f,
                a,b+r*1.25f,a-r*.27f,b+r*.24f,a-r,b,a-r*.24f,b-r*.22f);
    }

    private void paint() {
        for (int i=0;i<5;i++) detail(0x13000000 | (tint&0xffffff),120,126,119-i*15);
        switch(mode) {
            case 0: throne(false); break;
            case 1:
                for (int i=0;i<4;i++) line(0xff34897a,3,18+i*8,66,40+i*8,31);
                break;
            case 3: rays(); break;
            case 4: // Rain
                for(int i=0;i<6;i++) line(0xff5d91cc,3,23+i*38,18,16+i*38,55+i%3*10);
                break;
            case 5:
                for(int k=0;k<5;k++) {
                    int a=3+k*44,h=8+(k%3)*19;
                    shape(0xffca2709,a,230,a+3,85,a+21,h,a+27,73,a+40,57,a+41,237);
                    shape(0xffff8b18,a+4,199,a+13,104,a+25,h+35,a+24,104,a+36,88,a+41,215);
                }
                break;
            case 6: lightning(); break;
            case 7:
                for (int j=0;j<6;j++) {
                    line(0xff195471,2,14,26+j*32,232,26+j*32);
                    line(0xff195471,2,21+j*39,12,21+j*39,212);
                }
                break;
            case 8: case 10: rays(); break;
            case 9: throne(true); break;
            default: break;
        }
        // Mantle, raised collar and golden cloak clasp.
        shape(0xff05472b,0,246,17,181,72,152,170,148,228,183,259,248);
        shape(0xff09954a,3,244,20,184,71,163,45,186);
        shape(0xff034b2d,76,238,159,169,210,117,202,175,246,234);
        switch(mode) {
            case 0: pose(120,96,.72f,0);break;
            case 1: pose(119,94,.86f,0);break;
            case 2: pose(100,115,.83f,-15);break;
            case 3: pose(139,96,.81f,13);break;
            case 4: pose(115,123,.92f,-13);break;
            case 5: pose(120,126,1.04f,-5);break;
            case 6: pose(121,100,.77f,8);break;
            case 7: pose(117,100,.75f,-8);break;
            case 8: pose(149,115,.81f,12);break;
            case 9: pose(120,126,.79f,0);break;
            case 10: pose(147,97,.72f,8);break;
            default: pose(100,107,.79f,-8);break;
        }
        hood();
        pose(120,120,1,0);
        switch(mode) {
            case 0: steeple(); break;
            case 1: foldedArms(); break;
            case 2:
                line(INK,18,180,47,184,35,199,29,214,34,220,47,216,58,201,68,199,76);
                line(tint,11,180,47,184,35,199,29,214,34,220,47,216,58,201,68,199,76);
                detail(INK,199,97,11); detail(tint,199,97,7);
                fist(120,208,.68f,28);
                line(DARK,19,94,184,124,173,152,166);
                line(0xffbed6d0,11,94,184,124,173,152,166);
                break;
            case 3: timepiece(); break;
            case 4: facepalm(); break;
            case 5:
                for(int k=0;k<3;k++){
                    line(0xffffa00f,4,17+k*5,113-k*18,33+k*5,90-k*18);
                    line(0xffff6810,5,224-k*2,168-k*30,230-k*3,140-k*30);
                }
                shape(0xffff4d37,39,100,99,108,89,114);
                shape(0xffff6a32,152,105,231,77,162,106);
                break;
            case 6:
                fist(46,182,.75f,15);fist(196,181,.76f,-18);
                line(WHITE,3,12,158,35,146,14,142,26,121);
                line(WHITE,3,209,115,224,137,211,137,233,156);
                break;
            case 7: plan(); break;
            case 8: fist(58,140,1.09f,-13);star(31,49,13,LEMON);break;
            case 9: crown(); break;
            case 10: trophy(); break;
            default: coffee();break;
        }
    }

    private void hood() {
        final int black=DARK;
        final int steel=0xff829693;
        int emerald=mode==5?0xff14683b:0xff066c39;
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
        eyes();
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
    }
    private void eyes() {
        for (int i=0;i<2;i++) {
            int a=i==0?87:151;
            int r=i==0?1:-1;
            if (mode==11 || mode==4) {
                int d=mode==11?1:-1;
                line(tint,6,a-14,114,a,114+d*6,a+14,114);
            } else if (mode==10 || mode==9) {
                line(LEMON,7,a-14,119,a,108,a+14,119);
                if (mode==10) star(a,114,8,WHITE);
            } else if (mode==2 && i==1) {
                detail(0xffb18be3,a,113,19);detail(WHITE,a,113,15);
                detail(DARK,a+3,110,9);detail(WHITE,a+7,106,3);
                line(DARK,7,133,93,151,83,172,86);
            } else if (mode==7) {
                shape(tint,a-20,106,a+20,106,a+16,123,a-9,127,a-18,121);
                line(WHITE,3,a-12,119,a-4,111);
                line(tint,4,106,111,132,111);
            } else if (mode==3) {
                detail(tint,a,115,13);detail(DARK,a-4,121,7); detail(WHITE,a-6,118,3);
            } else if (mode==6) {
                detail(0xff9054cf,a,114,17); star(a,113,15,WHITE);
            } else {
                boolean furious=mode==5 || mode==8;
                int light=mode==5?0xffff3719:tint;
                int slope=furious?16:mode==1?2:8;
                shape(light,a-20*r,112-slope*.6f,a-8*r,109-slope*.4f,a+19*r,112+slope*.56f,
                        a+7*r,120+slope*.18f,a-8*r,119);
                line(WHITE,5,a-10*r,112-slope*.35f,a+10*r,114+slope*.26f);
                if (mode==1 || mode==2) detail(INK,a+(mode==2?5:0),114,5);
            }
        }
    }

    private void rays() {
        for(int j=0;j<16;j++) {
            double a=j*Math.PI/8;
            float l=(j%2==0?109:121);
            float u=(float)Math.sin(a),v=(float)Math.cos(a);
            shape(0x78000000|(tint&0xffffff),120+u*60,124+v*60,
                    120+u*l+v*8,124+v*l-u*8,120+u*l-v*8,124+v*l+u*8);
        }
    }
    private void throne(boolean gilded) {
        for(int i=0;i<7;i++) {
            int dx=21+33*i,top=i==3?0:13+14*(i%2);
            shape(gilded?0xff885318:0xff0d7458,dx-14,205,dx-15,top+34,dx,top,dx+14,top+34,dx+14,205);
            shape(gilded?GOLD:0xff40b988,dx-15,top+34,dx,top,dx-3,76,dx-11,140);
        }
    }
    private void lightning() {
        for(int sign:new int[]{-1,1}) {
            int a=120+sign*55;
            for(int w:new int[]{14,6,3})
                line(w==3?WHITE:w==6?0xffce95ff:0x888b31f5,w,a,8,a+sign*30,51,a+sign*10,49,
                        a+sign*42,96,a+sign*28,89,a+sign*55,141);
        }
    }
    private void steeple() {
        for (int d:new int[]{-1,1}) {
            shape(DARK,120,180,120+d*47,183,120+d*95,245,120+d*26,250);
            for(int i=0;i<4;i++){
                int a=120+d*(4+i*3),b=151+i*18;
                line(INK,16,a,b,a+d*28,b+17,a+d*50,b+45);
                line(i==0?WHITE:METAL,10,a,b,a+d*28,b+17,a+d*50,b+45);
                line(0xff486659,3,a+d*27,b+14,a+d*25,b+20);
            }
        }
    }
    private void foldedArms() {
        for(int d:new int[]{1,-1}) {
            int a=120-d*84;
            line(INK,45,a,195,120+d*19,222,120+d*76,198);
            line(d>0?0xff45665e:METAL,34,a,195,120+d*19,222,120+d*76,198);
            line(WHITE,4,a,183,120+d*14,209);
            for(int i=0;i<4;i++) {
                int x=a+d*(10+i*11);
                line(INK,5,x,181+i*3,x-6*d,205+i*3);
            }
        }
    }
    private void fist(float x,float y,float z,int tilt) {
        pose(x,y,z,tilt);
        shape(DARK,76,127,159,126,176,255,64,255);
        shape(JADE,87,144,149,147,168,255,72,255);
        shape(INK,68,103,77,79,135,69,161,81,167,126,155,160,103,170,75,146);
        shape(0xff5b7273,72,103,87,82,151,88,161,125,151,153,106,164,79,141);
        for(int j=0;j<4;j++) {
            int a=73+21*j,b=87-Math.min(j,3-j)*7;
            shape(DARK,a-3,b,a+11,b-10,a+20,b,a+20,b+38,a,b+42);
            shape(METAL,a,b,a+10,b-6,a+17,b,a+17,b+32,a+2,b+37);
            shape(WHITE,a,b,a+9,b-5,a+16,b,a+3,b+9,a+2,b+25);
            line(DARK,3,a+3,b+17,a+16,b+14);
        }
        line(INK,27,154,119,143,134,115,125);
        line(METAL,19,154,119,143,134,115,125);
        line(WHITE,4,144,128,118,121);
        line(INK,19,87,171,153,162);
        line(GOLD,12,87,171,153,162);
        pose(120,120,1,0);
    }
    private void timepiece() {
        line(INK,55,26,226,166,184);
        line(0xff61837d,44,26,226,166,184);
        detail(INK,77,184,47);detail(GOLD,77,184,41);detail(LEMON,77,184,35);detail(INK,77,184,30);
        for(int i=0;i<12;i++){
            double t=i*Math.PI/6;
            detail(LEMON,77+(float)Math.sin(t)*25,184+(float)Math.cos(t)*25,2);
        }
        line(WHITE,5,77,164,77,184,93,194);
        detail(GOLD,77,184,5);
        line(GOLD,6,29,130,18,114);
        line(GOLD,6,47,120,44,101);
    }
    private void facepalm() {
        line(INK,63,69,247,91,174,115,139);
        line(0xff68817c,51,69,247,91,174,115,139);
        for(int i=0;i<4;i++) {
            int a=76+i*17;
            line(INK,21,a,155-i*2,a+9,117-i*4,a+29,82+i*i*2);
            line(i<2?0xffc8d9ce:METAL,15,a,155-i*2,a+9,117-i*4,a+29,82+i*i*2);
            line(0xff395550,4,a+4,123-i*4,a+14,125-i*4);
        }
        line(METAL,16,84,171,63,143,61,119);
        shape(0xff52b8ff,184,65,171,92,175,104,189,108,197,97);
        detail(WHITE,181,97,4);
    }
    private void plan() {
        shape(0xff73efff,16,150,119,166,227,143,221,236,119,250,19,236);
        shape(0xff143e65,21,155,116,171,116,244,25,232);
        shape(0xff08638c,122,171,222,149,216,232,122,244);
        line(tint,4,42,181,84,189,84,221,42,213,42,181);
        line(tint,3,58,184,58,204,84,208);
        for(int j=0;j<4;j++) line(0xffa6faff,4,139,185+j*13,192,175+j*13);
        for(int a:new int[]{28,214}) for(int b=0;b<3;b++) line(METAL,8,a-10,195+b*11,a+10,195+b*11);
    }
    private void crown() {
        shape(INK,56,82,39,12,86,44,119,1,153,41,200,10,184,82);
        shape(GOLD,60,80,45,22,88,53,119,7,153,51,194,20,179,80);
        shape(LEMON,58,65,49,30,88,59,119,9,112,58);
        line(LEMON,8,59,79,121,67,180,79);
        shape(0xff008766,104,53,119,32,135,53,119,69);
        shape(0xff69ffbd,104,53,119,32,115,53);
        star(210,65,11,LEMON); star(36,120,10,LEMON);
    }
    private void trophy() {
        line(GOLD,9,51,130,20,121,24,150,57,166);
        line(GOLD,9,99,130,132,121,126,150,93,166);
        shape(INK,31,107,120,107,113,162,87,186,85,211,113,217,117,240,33,240,36,216,65,211,64,186,39,162);
        shape(GOLD,36,113,114,113,106,158,81,182,80,212,106,219,44,219,70,211,70,182,45,158);
        shape(LEMON,42,114,62,114,69,165,54,156);
        line(LEMON,7,35,114,114,114);
        star(78,142,14,0xffa95a0a);
        line(GOLD,5,46,230,103,230);
        star(33,72,13,LEMON);star(198,64,11,WHITE);star(208,161,17,LEMON);
        for(int i=0;i<5;i++) line(i%2==0?JADE:LEMON,6,19+i*41,26-i%2*14,25+i*41,35-i%2*14);
    }
    private void coffee() {
        for(int i=0;i<2;i++) {
            int a=164+i*26;
            line(0xaaf3fff9,6,a,139,a+6,120,a-4,103,a+4,83);
        }
        detail(0xffc0d7d2,207,181,25);detail(DARK,207,180,14);
        shape(0xffc3d9d5,116,153,209,153,201,202,186,218,141,218,124,202);
        shape(WHITE,117,155,179,155,171,212,143,212,128,199);
        line(WHITE,11,117,154,208,154);line(0xff512710,5,126,154,200,154);
        for(int i=0;i<3;i++) line(METAL,10,101,193+i*12,138,184+i*12);
        star(163,187,13,JADE);
    }
}
