# servidor de mentira para probar la respuesta desde la notificación
import http.server,json
class H(http.server.BaseHTTPRequestHandler):
    def r(s,c,o):
        b=json.dumps(o).encode(); s.send_response(c); s.send_header('Content-Length',str(len(b))); s.end_headers(); s.wfile.write(b)
    def log_message(s,*a): pass
    def anota(s,b=''): open('sal/pedidos.txt','a').write(s.command+' '+s.path+' '+b+'\n')
    def do_GET(s):
        s.anota()
        if 'reglas' in s.path: return s.r(200,{'fields':{'prohibidas':{'stringValue':'groseria'}}})
        s.r(200,{'fields':{'cli':{'stringValue':'C'},'dueno':{'stringValue':'T'},'ultimo':{'integerValue':'5'}}})
    def do_POST(s):
        b=s.rfile.read(int(s.headers.get('Content-Length',0))).decode(); s.anota(b)
        s.r(200,{'id_token':'IDT','refresh_token':'RT2'} if 'token?key' in s.path else {'ok':True})
http.server.ThreadingHTTPServer(('0.0.0.0',8099),H).serve_forever()
