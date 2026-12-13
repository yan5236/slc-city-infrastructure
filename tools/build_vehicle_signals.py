"""生成拨杆卡位、回弹和家用车继电器。对比片段直接解码最终 OGG，按游戏的明暗相位和音高合成。"""
from pathlib import Path
import subprocess
import json
import numpy as np

OUT=Path(__file__).resolve().parents[1]/'src/vehicle/resources/assets/slcatcityfacilities'
RATE=44100

def sound(name,events):
    """合成一组有时间差的机械碰撞，分别提供起始时间、基频、强度、衰减和接触噪声比例。"""
    rng=np.random.default_rng(1212)
    t=np.arange(int(RATE*.235))/RATE
    y=np.zeros_like(t)
    for start,hz,gain,decay,texture in events:
        u=np.maximum(t-start,0)
        noise=rng.standard_normal(t.size)
        noise=np.convolve(noise,np.hanning(11)/3.75,mode="same")
        v=2*np.pi*hz*u
        resonant=np.sin(v)+.46*np.sin(v*1.68)+.23*np.sin(v*2.82)
        y+=gain*np.minimum(1,u*5300)*np.exp(-u*decay)*(resonant+texture*noise*np.exp(-u*64))
    # 模拟仪表台下到挡风玻璃的一次很弱的反射，尾部淡出避免剪断。
    y[278:]+=y[:-278]*.115
    y*=np.clip((.235-t)*80,0,1)
    pcm=(y*.79/np.max(np.abs(y))).astype('<f4')
    subprocess.run(['ffmpeg','-y','-loglevel','error','-f','f32le','-ar',str(RATE),'-ac','1','-i','-',
                    '-c:a','libvorbis','-q:a','7',str(OUT/'sounds'/(name+'.ogg'))],input=pcm.tobytes(),check=True)

def compare(target):
    """解码两款继电器和拨杆，按各自的音量与变调写入单声道 WAV，仅供离线审听。"""
    y=np.zeros(6*RATE)
    def add(name,start,gain,pitch):
        """将指定样本按线性重采样混入时间轴，保留声音的真实间隔。"""
        data=subprocess.check_output(['ffmpeg','-loglevel','error','-i',str(OUT/'sounds'/(name+'.ogg')),'-f','f32le','-'])
        v=np.frombuffer(data,dtype='<f4')
        a=np.arange(0,len(v)-1,pitch)
        offset=round(start*RATE)
        y[offset:offset+len(a)]+=gain*np.interp(a,np.arange(len(v)),v)
    for base,relay in [(.2,'s7_relay'),(3.2,'s12_relay')]:
        add('indicator_stalk',base,.35,1)
        for n in range(6):add(relay,base+.049+.4*n,.26,1 if n%2==0 else .78)
        add('indicator_return',base+2.36,.27,1)
    subprocess.run(['ffmpeg','-y','-loglevel','error','-f','f32le','-ar',str(RATE),'-ac','1','-i','-',str(target)],
                   input=(y*.85/np.max(abs(y))).astype('<f4').tobytes(),check=True)

if __name__=='__main__':
    sound('indicator_stalk',[(.003,321,.48,96,1.7),(.019,610,.28,170,2.4),(.039,205,1,54,1),(.042,1140,.32,143,.9),(.063,355,.24,115,1.4)])
    sound('indicator_return',[(.003,412,.8,84,1.6),(.011,1170,.35,118,1.1),(.026,257,.54,72,.8)])
    sound('s12_relay',[(.003,765,.77,72,.52),(.004,1650,.20,117,1.5),(.014,484,.40,70,.68),(.018,1060,.14,108,.23)])
    manifest=OUT/'sounds.json'
    events=json.loads(manifest.read_text())
    for name in ['indicator_stalk','indicator_return','s12_relay']:
        events[name]=dict(sounds=['slcatcityfacilities:'+name])
    manifest.write_text(json.dumps(events,indent=2)+chr(10),encoding="utf8",newline="\n")
    target=OUT.parents[4]/'build'/'signal-comparison.wav'
    target.parent.mkdir(parents=True,exist_ok=True)
    compare(target)
