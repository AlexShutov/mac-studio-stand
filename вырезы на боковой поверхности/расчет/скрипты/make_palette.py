# -*- coding: utf-8 -*-
import os
from PIL import Image, ImageDraw, ImageFont
OUT=r'C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности\расчет\палитра_цветов_вставок.png'
groups=[
 ('A · Светло-синие / холодный свет', [
   ('A1 Ледяной голубой (Компас сейчас)', (140,230,255), '#8CE6FF'),
   ('A2 Электрик циан (PETG в рендере)', (110,238,255), '#6EEEFF'),
   ('A3 Аква-свет (световая полоса)', (150,225,255), '#96E1FF'),
   ('A4 Ледяной белый', (235,250,255), '#EBFAFF'),
   ('A5 Бледный PETG (печать)', (232,244,255), '#E8F4FF'),
   ('A6 Бледный TPU (печать)', (217,242,255), '#D9F2FF'),
 ]),
 ('B · Малина / коралл / фиолет (тёплое свечение)', [
   ('B1 Малина', (248,38,142), '#F8268E'),
   ('B2 Коралл', (255,126,74), '#FF7E4A'),
   ('B3 Розовый блик', (255,80,140), '#FF508C'),
   ('B4 Румянец кромки', (255,210,225), '#FFD2E1'),
   ('B5 Малиновый bloom', (255,64,155), '#FF409B'),
   ('B6 Фиолетовый bloom', (150,40,210), '#9628D2'),
 ]),
 ('C · Графит / слива / металл (корпус и фон)', [
   ('C1 Графитовая слива верх', (62,46,78), '#3E2E4E'),
   ('C2 Графитовая полоса', (78,60,98), '#4E3C62'),
   ('C3 Тёмно-пурпурная кромка', (120,40,120), '#782878'),
   ('C4 Фиолетовая кромка', (150,120,190), '#9678BE'),
   ('C5 Графит стенки', (72,84,100), '#485464'),
   ('C6 Островок / деталь', (96,108,122), '#606C7A'),
 ]),
]
W=1500; cardw=455; cardh=88; gap=18; margin=34; group_title_h=44
H=margin*2+3*group_title_h+3*(2*cardh+gap)+2*22+60
img=Image.new('RGB',(W,H),(17,15,24)); d=ImageDraw.Draw(img)
def font(sz,bold=False):
    for name in (['DejaVuSans-Bold.ttf'] if bold else ['DejaVuSans.ttf']):
        p=os.path.join(r'C:\Windows\Fonts',name)
        if os.path.exists(p): return ImageFont.truetype(p,sz)
    return ImageFont.load_default()
f_title=font(26,True); f_name=font(18); f_rgb=font(17); f_small=font(15)
y=margin
for title,items in groups:
    d.text((margin,y),title,font=f_title,fill=(235,240,255)); y+=group_title_h
    for i,(name,rgb,hexv) in enumerate(items):
        col=i%3; row=i//3
        x=margin+col*(cardw+gap); yy=y+row*(cardh+gap)
        d.rounded_rectangle([x,yy,x+cardw,yy+cardh],radius=14,fill=(28,26,36),outline=(55,52,70),width=2)
        d.rounded_rectangle([x+10,yy+10,x+96,yy+cardh-10],radius=10,fill=rgb,outline=(240,245,255),width=2)
        d.text((x+112,yy+14),name,font=f_name,fill=(235,240,255))
        d.text((x+112,yy+42),f'RGB {rgb[0]}, {rgb[1]}, {rgb[2]}   {hexv}',font=f_rgb,fill=(170,220,255))
    y+=2*(cardh+gap)+22
d.text((margin,H-48),'Тёмный фон рендера: #1A0924 RGB 26,9,36 · низ #07040D RGB 7,4,13 · текущий цвет Компас: A1 #8CE6FF',
       font=f_small,fill=(150,160,185))
img.save(OUT)
print('saved',OUT,img.size)
