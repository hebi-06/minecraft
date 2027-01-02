"""마법책 디자인 한 장 (2027-01-02 — 사용자에게 보여 주는 그림): python3 tools/weapon_tome_sheet.py out.png [yaw] [컨셉,컨셉…]"""
import json,os,sys
HERE=os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0,HERE)
import numpy as np
from PIL import Image,ImageDraw,ImageFont
import weapon_sheet as WS, weapon_laevateinn as L, weapon_tomes as T
R=json.load(open(HERE+'/../core/src/main/resources/mmorpg/rules_more.json'))['WEAPON_CONCEPTS']['concepts']
G={'common':('일반',(190,196,204)),'rare':('희귀',(96,160,255)),'noble':('고귀',(190,120,255)),'hero':('영웅',(255,190,80)),'transcend':('초월',(255,104,104))}
order=['common','rare','noble','hero','transcend']
WS.POSE['tome']=(int(sys.argv[2]) if len(sys.argv)>2 else 122,18,0)
_cut=WS.cut
def cut(*a):
    im=_cut(*a); b=im.getchannel('A').point(lambda v:255 if v>12 else 0).getbbox(); return im.crop(b) if b else im
WS.cut=cut
items=[(order.index(R[k]['grade']),R[k]['name'],k,T.TOMES[k],R[k]['rgb']) for k in T.TOMES if k in R]
items.sort(key=lambda a:a[0])
only=sys.argv[3].split(',') if len(sys.argv)>3 else None
cells=[]
from PIL import ImageFilter
def card(model,frame,W,H,_t,name,sub,tint):
    yy,xx=np.mgrid[0:H,0:W]; r=np.hypot((xx-W*.5)/(W*.62),(yy-H*.56)/(H*.6)); k=np.clip(1-r,0,1)[...,None]**1.25
    bg=np.array([13,14,22.])*(1-k)+(np.array(tint,float)*.42+8)*k
    out=Image.fromarray(np.clip(bg,0,255).astype(np.uint8),'RGB').convert('RGBA'); yaw,p,ro=WS.POSE['tome']
    im=cut(model,frame,yaw,p,ro,10.); f=min((W-26)/im.width,(H-76)/im.height); im=cut(model,frame,yaw,p,ro,10.*f)
    l=Image.new('RGBA',(W,H),(0,0,0,0)); l.alpha_composite(im,(max(0,(W-im.width)//2),max(0,66+(H-76-im.height)//2)))
    g=np.asarray(l.filter(ImageFilter.GaussianBlur(9))).astype(float); g[...,3]*=.55; out.alpha_composite(Image.fromarray(g.astype(np.uint8),'RGBA')); out.alpha_composite(l)
    d=ImageDraw.Draw(out); d.text((17,30),name,font=ImageFont.truetype(WS.FONT_B,26,index=1),fill=tuple(int(c*.5+127) for c in tint),stroke_width=2,stroke_fill=(8,9,14)); return out.convert('RGB')
W,H=288,300
for g,name,k,make,rgb in items:
    if only and k not in only: continue
    whole,strip,_,_=L.build(make()); fr=L.frames_of(whole,strip)
    c=card(whole,fr[3],W,H,'tome',name,'',rgb)
    d=ImageDraw.Draw(c); gn,gc=G[order[g]]; d.text((18,7),gn,font=ImageFont.truetype(WS.FONT_B,20,index=1),fill=gc); cells.append(c)
if not only:
    for nm,sub,make,rgb in (('엘리멘탈리스트','각성 스킨',T.skin_elementalist,(70,200,190)),('스피릿 브롤러','반전 스킨',T.skin_spiritbrawler,(210,90,60))):
        whole,strip,_,_=L.build(make()); fr=L.frames_of(whole,strip)
        c=card(whole,fr[3],W,H,'tome',nm,'',rgb); d=ImageDraw.Draw(c); d.text((18,7),sub,font=ImageFont.truetype(WS.FONT_B,20,index=1),fill=(230,232,240)); cells.append(c)
C=4; rows=(len(cells)+C-1)//C; S=Image.new('RGB',(C*(W+6)+6,rows*(H+6)+6),(8,9,14))
for i,c in enumerate(cells): S.paste(c,(6+(i%C)*(W+6),6+(i//C)*(H+6)))
S.save(sys.argv[1]); print(S.size,len(cells))
