"""Python port of SoundDetector.kt, reading the sound groups straight from BuiltInSounds.kt,
so desktop tests use exactly the app's logic. Keep in sync if you change the Kotlin code."""
import os
import re

_KT = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "java", "com", "hearme", "app", "domain", "BuiltInSounds.kt")
src = open(_KT, encoding="utf-8").read()
sounds=[]
for m in re.finditer(r'BuiltInSound\(\s*"(\w+)",.*?mapOf\((.*?)\),\s*mapOf\(.*?\),(\s*safetyCritical = true)?', src, re.S):
    labels=dict((a,float(b)) for a,b in re.findall(r'"([^"]+)" to ([0-9.]+)f', m.group(2)))
    sounds.append((m.group(1),labels,bool(m.group(3))))
class Det:
    def __init__(s,window=3,topK=5,need=2,margin=1.2,safety=0.6,minEv=0.08):
        s.w,s.k,s.need,s.margin,s.safety,s.minEv=window,topK,need,margin,safety,minEv; s.raw={};s.top={}
    def process(s,scores):
        top=sorted(scores.items(),key=lambda kv:-kv[1])[:s.k]; tops={k for k,_ in top}
        silent= bool(top) and top[0][0]=="Silence"
        sm={};hits={}
        for key,labels,saf in sounds:
            g=0.0 if silent else max([scores.get(l,0)*w for l,w in labels.items()]+[0])
            r=s.raw.setdefault(key,[]); r.append(g); del r[:-s.w]
            t=s.top.setdefault(key,[]); t.append((not silent) and any(l in tops for l in labels)); del t[:-s.w]
            sm[key]=sum(r)/s.w; hits[key]=sum(t)
        cands=sorted([x for x in sounds if sm[x[0]]>=s.minEv and hits[x[0]]>=s.need],key=lambda x:-sm[x[0]])
        if not cands: return None,False,sm
        win=cands[0]; ws=sm[win[0]]
        others=[x for x in sounds if x[0]!=win[0]]; run=max(others,key=lambda x:sm[x[0]]); rs=sm[run[0]]
        if not win[2]:
            saf=[x for x in cands if x[2] and sm[x[0]]>=s.safety*ws]
            if saf: return saf[0][0],False,sm
            if rs*s.margin>ws:
                return (run[0],False,sm) if run[2] and hits[run[0]]>=1 else (None,True,sm)
        return win[0],False,sm
