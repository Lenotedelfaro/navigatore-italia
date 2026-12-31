# icona piena 512: stessa elaborazione di tools/marchio.py, senza angoli trasparenti
import re,sys
src=open('/home/user/navigatore-italia/tools/marchio.py').read()
src=src.split("def con_margine")[0].replace("pathlib.Path(__file__).parent.parent","pathlib.Path('/home/user/navigatore-italia')").replace("W.mkdir(exist_ok=True)","None")
exec(src)
im=Image.fromarray(piena).resize((512,512),Image.LANCZOS).convert('RGBA'); im.save('/tmp/scheda/icona-512.png',optimize=True)
k=Image.new('L',(512,512),0); ImageDraw.Draw(k).rounded_rectangle((0,0,511,511),154,fill=255); v=Image.new('RGB',(1060,512),'white'); v.paste(im.convert('RGB'),(0,0)); v.paste(im.convert('RGB'),(548,0),k); v.save('/tmp/s/icona-vista.png')
