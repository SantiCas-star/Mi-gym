import json, os, re, subprocess, time, traceback
OUT='/tmp/vistas'; os.makedirs(OUT, exist_ok=True)
P='com.santicas.migym'
def sh(*a): return subprocess.run(['adb',*a],capture_output=True,text=True).stdout
def shot(n):
    open(f'{OUT}/{n}.png','wb').write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
def tap(text):
    for _ in range(8):
        sh('shell','rm','-f','/sdcard/u.xml'); sh('shell','uiautomator','dump','/sdcard/u.xml')
        x=sh('shell','cat','/sdcard/u.xml')
        m=re.search(r'(?:text|content-desc)="%s"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"'%re.escape(text),x)
        if m:
            a,b,c,d=map(int,m.groups()); sh('shell','input','tap',str((a+c)//2),str((b+d)//2)); time.sleep(2); return
        time.sleep(1)
    raise Exception('no se encontró '+text)
def start(*extra):
    sh('shell','am','start','-W','-n',P+'/.MainActivity',*extra); time.sleep(6)
try:
    sh('install','app/build/outputs/apk/release/app-release.apk')
    sh('shell','pm','grant',P,'android.permission.POST_NOTIFICATIONS')
    sh('root'); time.sleep(5); sh('wait-for-device')
    today=int(sh('shell','date','+%u').strip())-1
    def item(u,e,s,r): return dict(uid=u,exercise=e,sets=s,reps=r,rest=60)
    days=[dict(name='',items=[]) for _ in range(7)]
    days[today]=dict(name='Espalda 2',items=[item('a','chin-up',4,8),item('b','bent-over-row',4,10),item('c','close-grip-lat-pulldown',3,12),item('d','barbell-curl',3,10)])
    days[(today+1)%7]=dict(name='Pierna 1',items=[item('e','leg-curl',4,10)])
    data=dict(active=0,routines=[dict(name='A',days=days),dict(name='B',days=[dict(name='',items=[]) for _ in range(7)])],logs=[],swaps={},skipped=[],assisted={})
    open('/tmp/datos.json','w').write(json.dumps(data))
    sh('logcat','-c')
    start(); sh('shell','am','force-stop',P)
    sh('shell','mkdir','-p',f'/data/data/{P}/files')
    sh('push','/tmp/datos.json',f'/data/data/{P}/files/datos.json')
    owner=sh('shell','stat','-c','%u:%g',f'/data/data/{P}').strip()
    sh('shell','chown','-R',owner,f'/data/data/{P}/files'); sh('shell','restorecon','-R',f'/data/data/{P}')
    # Como el play del widget: debe quedarse en la pantalla de inicio
    start('--ei','tab','2'); shot('1-inicio'); time.sleep(1); shot('2-desfile'); time.sleep(1); shot('2b')
    tap('Cambiar lo de hoy'); shot('3-cambiar'); tap('Pierna 1'); shot('4-pierna')
    tap('Cambiar lo de hoy'); tap('Espalda 2')
    tap('Iniciar'); shot('5-ejercicio')
    tap('Terminé la serie'); shot('6-sin-peso'); tap('Con peso'); shot('7-con-peso'); tap('Sin peso'); tap('Guardar sin descanso') if False else None
    sh('shell','input','swipe','500','1900','500','500','200'); time.sleep(2); shot('8-abajo')
    tap('Guardar sin descanso'); shot('9-guardado')
except Exception:
    open(f'{OUT}/error.txt','w').write(traceback.format_exc()); shot('error')
open(f'{OUT}/crash.txt','w').write(sh('logcat','-d','-b','crash'))
