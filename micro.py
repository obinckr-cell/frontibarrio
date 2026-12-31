# abre la página real en la app de prueba y graba 2 segundos con el micrófono
import json,subprocess,time,urllib.request,websocket,re,sys
sh=lambda c:subprocess.run(c,shell=True,capture_output=True,text=True).stdout
pid=sh('adb shell pidof com.frontibarrio.app').strip(); sh(f'adb forward tcp:9222 localabstract:webview_devtools_remote_{pid}')
t=json.load(urllib.request.urlopen('http://localhost:9222/json'))[0]; print('página',t['url'])
w=websocket.create_connection(t['webSocketDebuggerUrl'],suppress_origin=True); n=0
def ev(x):
    global n; n+=1; w.send(json.dumps({'id':n,'method':'Runtime.evaluate','params':{'expression':x,'awaitPromise':True,'returnByValue':True,'userGesture':True}}))
    while 1:
        m=json.loads(w.recv())
        if m.get('id')==n: return m['result'].get('result',{}).get('value',m['result'])
print('puente',ev("WifoodNative.version()+' '+WifoodNative.microfono()"))
ev("""window.R='esperando';(async()=>{try{const st=await navigator.mediaDevices.getUserMedia({audio:true});const r=new MediaRecorder(st,{mimeType:'audio/webm;codecs=opus',audioBitsPerSecond:24000}),p=[];
r.ondataavailable=e=>p.push(e.data);r.onstop=async()=>{const b=new Blob(p,{type:'audio/webm'}),a=new Audio(URL.createObjectURL(b));try{await a.play();await new Promise(z=>setTimeout(z,900));R='grabó '+b.size+' bytes y se escucha: '+(a.currentTime>0)}catch(e){R='grabó '+b.size+' no suena '+e}};r.start(500);setTimeout(()=>r.stop(),2500)}catch(e){R='error '+e.name+' '+e.message}})();1""")
time.sleep(4); sh('adb exec-out screencap -p > sal/3-permiso.png')
sh('adb shell uiautomator dump /sdcard/u.xml'); x=sh('adb shell cat /sdcard/u.xml')
m=re.search(r'permission_allow_foreground_only_button"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]',x); print('ventana de permiso:',bool(m))
if m: a=list(map(int,m.groups())); sh(f'adb shell input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}')
time.sleep(9); print('audio:',ev('R'))
