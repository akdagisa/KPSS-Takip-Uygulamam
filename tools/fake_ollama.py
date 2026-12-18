"""Sahte Ollama: GERÇEK MODEL DEĞİLDİR. Model indirmeden arayüzü ve entegrasyonu denemek içindir.
Çalıştır: python tools/fake_ollama.py  (11434 portunu kullanır; gerçek Ollama açıksa önce onu kapat)
Cevaplar "[SAHTE MODEL]" ile başlar.
"""
# Ollama'nın /api/tags ve /api/chat biçimini taklit eden TEST sunucusu. Gerçek model değildir.
import json, re, sys
from http.server import BaseHTTPRequestHandler, HTTPServer
import os, tempfile
LOG = open(os.path.join(tempfile.gettempdir(), 'fake_ollama.log'), 'a', encoding='utf-8')  # gelen istekler (inceleme için)
class H(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def send(self, obj, code=200):
        b = json.dumps(obj, ensure_ascii=False).encode()
        self.send_response(code); self.send_header('Content-Type', 'application/json'); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)
    def do_GET(self):
        if self.path == '/api/tags': return self.send({'models': [{'name': 'qwen2.5:7b'}]})
        self.send({'error': 'not found'}, 404)
    def do_POST(self):
        n = self.headers.get('Content-Length'); req = json.loads(self.rfile.read(int(n))) if n else None
        if req is None: return self.send({'error': 'Content-Length yok'}, 411)
        LOG.write(json.dumps(req, ensure_ascii=False) + '\n'); LOG.flush()
        msgs = req['messages']; user = [m for m in msgs if m['role'] == 'user'][-1]['content'].lower()
        if req.get('format'):   # hızlı kayıt: basit kurallarla "model çıktısı" üret
            g = lambda p: (int(m.group(1)) if (m := re.search(p, user)) else None)
            topic = next((t for t in ['paragraf', 'problemler', 'oran orantı', 'kümeler', 'türev'] if t in user), None)
            out = {'subject': 'Matematik' if 'matematik' in user else None, 'topic': topic,
                   'date': None, 'startTime': None, 'endTime': None, 'durationMinutes': g(r'(\d+)\s*(?:dk|dakika)'),
                   'breakMinutes': None, 'studyType': 'PRACTICE' if 'soru' in user else None,
                   'questionsSolved': g(r'(\d+)\s*soru'), 'correct': g(r'(\d+)\S*\s*doğru'), 'wrong': g(r'(\d+)\S*\s*yanlış'),
                   'blank': None, 'selfRating': None, 'notes': None}
            if 'dün' in user: import datetime; out['date'] = str(datetime.date.today() - datetime.timedelta(days=1))
            return self.send({'model': req['model'], 'done': True, 'message': {'role': 'assistant', 'content': json.dumps(out)}})
        tool_msgs = [m for m in msgs if m['role'] == 'tool']
        if not tool_msgs:
            if 'geçen hafta' in user: call = ('get_report', {'period': 'weekly', 'offset': -1})
            elif 'öncelik' in user or 'odak' in user: call = ('get_weak_topics', {})
            elif 'tarih' in user: call = ('get_upcoming_dates', {'days': 60})
            else: call = ('get_overview', {})
            return self.send({'model': req['model'], 'done': True, 'message': {'role': 'assistant', 'content': '',
                              'tool_calls': [{'function': {'name': call[0], 'arguments': call[1]}}]}})
        data = json.loads(tool_msgs[-1]['content']); name = tool_msgs[-1].get('tool_name')
        if name == 'get_overview':
            txt = f"[SAHTE MODEL] Bu hafta **{data['buHaftaDakika']} dk** çalıştın; hedefin {data['haftalikHedefDakika']} dk (%{data['hedefYuzdesi']})."
        elif name == 'get_weak_topics':
            k = data['oncelikliKonular'][:2]
            txt = "[SAHTE MODEL] Öncelik sırası:\n" + "\n".join(f"- **{x['konu']}**: {x['gerekceler'][0]}" for x in k)
        elif name == 'get_report':
            txt = f"[SAHTE MODEL] {data['donem']}: {data['gerceklesenDakika']} / {data['hedefDakika']} dk.\n" + "\n".join('- ' + o for o in data['oneriler'][:2])
        else:
            txt = "[SAHTE MODEL] Yaklaşan: " + ", ".join(f"{i['title']} ({i['daysUntil']} gün)" for i in data[:3])
        self.send({'model': req['model'], 'done': True, 'message': {'role': 'assistant', 'content': txt}})
HTTPServer(('127.0.0.1', 11434), H).serve_forever()
