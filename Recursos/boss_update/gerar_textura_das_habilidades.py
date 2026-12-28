# Texture of the new skills: dead flesh on the left, bone on the right. Each face is flat, with a light edge and a dark one.
from PIL import Image
im=Image.new('RGBA',(64,64),(0,0,0,0)); px=im.load()
def shade(c,k): return tuple(max(0,min(255,int(v*k))) for v in c)+(255,)
def face(x,y,w,h,c,k,grad=0.0,cap=None):
    for j in range(h):
        for i in range(w):
            m=k*(1-grad*j/max(1,h-1))
            if w>2 and i==0: m*=1.10
            if w>2 and i==w-1: m*=0.84
            px[x+i,y+j]=shade(c,m)
def box(u,v,w,h,d,c,grad=0.0):
    face(u+d,v,w,d,c,1.12); face(u+d+w,v,w,d,c,0.7)
    for x,ww,k in((u,d,0.86),(u+d,w,1.0),(u+d+w,d,0.86),(u+2*d+w,w,0.95)): face(x,v+d,ww,h,c,k,grad)
F=(122,122,138); N=(70,64,84); B=(226,219,203)
box(0,0,3,12,3,F,0.35); box(12,0,4,4,2,F,0.1); box(0,16,1,4,1,F,0.1); box(4,16,1,3,1,F,-0.05); box(8,16,1,4,1,F,0.1)
for x in range(4,8): px[x,17]=N+(255,)     # nails
# two tendons down the forearm
for y in range(5,14): px[4,y]=shade(F,0.78)
box(32,0,3,15,4,B,0.38); box(46,0,3,12,4,B,0.12); box(32,20,3,11,3,B,0.08); box(46,20,2,10,2,B,-0.06)
# a groove along each rib
for u,v,w,h,d in((32,0,3,15,4),(46,0,3,12,4),(32,20,3,11,3)):
    for y in range(v+d+1,v+d+h-1):
        for x in(u+d+1,u+2*d+w+1): r,g,b,a=px[x,y]; px[x,y]=(int(r*.87),int(g*.86),int(b*.85),255)
import sys; im.save(sys.argv[1])
