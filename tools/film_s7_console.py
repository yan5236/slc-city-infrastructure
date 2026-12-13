"""复用项目的本机 TCP 测试启动器，录制两个真实客户端和各自的 OpenAL 混音。"""
from pathlib import Path
import copy
import json
import socket
import re
import subprocess
import sys
import time
import numpy as np
from verify_network import ROOT, launch, close

TARGET = '1.21.11-neoforge'
VERSION = ROOT / 'versions' / TARGET
OUTPUT = VERSION / 'build/vehicle-test' / ('console-' + str(time.time_ns()))
LOCAL = ROOT / '.local'


def demo(directory):
    """只为司机合成三种格式的器乐和计时歌词，短 OGG 用于验证自然结束后配乐续播。"""
    directory.mkdir()
    t = np.arange(40 * 44100) / 44100
    wave = np.zeros_like(t)
    chords = [(50, 57, 61, 64, 69), (45, 52, 59, 61, 64), (47, 54, 57, 62, 66), (43, 50, 57, 59, 62)]
    for i in range(160):
        start = i * .25
        chord = chords[i // 8 % 4]
        a = int(start * 44100)
        u = t[a:a + 2 * 44100] - start
        note = chord[[1, 3, 4, 2, 1, 2, 4, 3][i % 8]] + 12
        phase = np.pi * 880 * 2 ** ((note - 69) / 12) * u
        wave[a:a + len(u)] += (.105 * np.sin(phase) + .03 * np.sin(2.001 * phase)) * np.exp(-u * 4) * np.minimum(u * 170, 1)
        if i % 8 == 0:
            for n in chord:
                wave[a:a + len(u)] += .054 * np.sin(2 * np.pi * 440 * 2 ** ((n - 69) / 12) * u) * np.sin(np.pi * u / 2) ** .5
        if i % 2 == 0:
            wave[a:a + len(u)] += .15 * np.sin(320 * u + 19 * (1 - np.exp(-32 * u))) * np.exp(-u * 14)
    wave = (wave + .23 * np.roll(wave, 16538)) * np.minimum(1, 40 - t)
    for name in ('Aster - 逆光海岸.mp3', 'Lumen - 微光.ogg', 'Sol - 日落之前.wav'):
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-f', 'f32le', '-ar', '44100', '-ac', '1',
                        '-i', '-', '-ac', '2', str(directory / name)],
                       input=(wave[:66150] if name.endswith('.ogg') else wave).astype('<f4').tobytes(), check=True)
    lines = ['穿过清晨的雾', '海风从车窗经过', '把城市留在身后', '沿着光的方向', '看见远方的海',
             '让时针慢一点', '天边亮起的蓝', '是我们走过的路', '越过下一个弯', '去听潮汐的回声']
    (directory / 'Aster - 逆光海岸.lrc').write_text('\n'.join(
        f'[00:{i * 2:02d}.00]{lines[i % len(lines)]}' for i in range(20)), encoding='utf-8')


def export(root):
    """按每十刻记录的实际 OpenAL 写入位置对齐两条独立混音，生成原视角和并排视频，不另加配乐。"""
    for side in ['client', 'observer']:
        log = (root / (side + '.log')).read_text('utf-8', errors='replace')
        assert 'S7 FILM PASS' in log
        marks = re.findall(r'S7 FRAME (\d+) (\d+)', log)
        start = np.median([(int(n) - 68) / 192000 - (int(i) - 6) / 20 for i, n in marks])
        subprocess.run(['ffmpeg', '-y', '-v', 'error', '-framerate', '20', '-start_number', '6',
                        '-i', str(root / side / 'screenshots/%04d.png'), '-ss', str(start),
                        '-i', str(root / side / 'sound.wav'), '-map', '0:v', '-map', '1:a', '-c:v', 'libx264',
                        '-preset', 'veryfast', '-crf', '15', '-threads', '4', '-pix_fmt', 'yuv420p', '-c:a', 'aac',
                        '-b:a', '192k', '-t', '42', '-movflags', '+faststart', str(root / (side + '.mp4'))], check=True)
    subprocess.run(['ffmpeg', '-y', '-v', 'error', '-i', str(root / 'client.mp4'), '-i', str(root / 'observer.mp4'),
                    '-filter_complex', '[0:v][1:v]hstack=inputs=2[v]', '-map', '[v]', '-map', '1:a',
                    '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '16', '-threads', '6',
                    '-pix_fmt', 'yuv420p', '-c:a', 'copy', '-movflags', '+faststart', str(root / 'S7-Duo.mp4')], check=True)


def run():
    """仅在已有 EULA 授权的回环服上运行。--r3 只验证两端灯窗交互，默认保留原有音乐实录。"""
    controls = '--r3' in sys.argv
    if 'eula=true' not in (VERSION / 'run/server/eula.txt').read_text('utf-8-sig').splitlines():
        raise RuntimeError('测试服务端尚未获得授权')
    config = json.loads((LOCAL / f'network-launch-{TARGET}.json').read_text('utf-8'))
    config['observer'] = copy.deepcopy(config['client'])
    args = Path(config['client']['command'][-1][1:]).read_text('utf-8')
    with socket.socket() as probe:
        probe.bind(('127.0.0.1', 0))
        port = probe.getsockname()[1]
    OUTPUT.mkdir(parents=True)
    run_args = OUTPUT / 'client.args'
    run_args.write_text(re.sub(r'127\.0\.0\.1:\d+', f'127.0.0.1:{port}', args), encoding='utf-8')
    for side in ['client', 'observer']:
        config[side]['command'][-1] = '@' + str(run_args)
    print(OUTPUT, flush=True)
    for side in ['server', 'client', 'observer']:
        directory = OUTPUT / side
        directory.mkdir()
        cfg = config[side]
        cfg['directory'] = str(directory)
        cfg['command'][1:1] = ['-Ds7.console=true', '-Xmx2304m']
        if controls:
            cfg['command'].insert(1, '-Ds7.controls=true')
        if side == 'server':
            (directory / 'eula.txt').write_text('eula=true\n')
            (directory / 'server.properties').write_text(
                f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nlevel-type=minecraft:flat\n'
                'view-distance=4\nsimulation-distance=3\nmax-players=2\ngenerate-structures=false\n'
                'difficulty=peaceful\ngamemode=creative\nspawn-protection=0\n'
                'generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},'
                '{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains"}\n')
        else:
            if side == 'client':
                if not controls:
                    demo(directory / 'demo')
            else:
                cfg['command'].insert(1, '-DparkingNetworkObserver=true')
            (directory / 'options.txt').write_text(
                'onboardAccessibility:false\ntutorialStep:none\nguiScale:2\nlang:zh_cn\nsoundCategory_music:0.85\n'
                'soundCategory_record:1.0\nsoundCategory_master:1.0\npauseOnLostFocus:false\n')
            ini = directory / 'mix.ini'
            ini.write_text('[general]\ndrivers=wave\nfrequency=48000\nchannels=stereo\nsample-type=int16\n'
                           f'[wave]\nfile={(directory / "sound.wav").as_posix()}\n')
            cfg['environment']['ALSOFT_CONF'] = str(ini)
    processes = {}
    deadline = time.monotonic() + 260
    try:
        for side in ['server', 'client', 'observer']:
            log = OUTPUT / (side + '.log')
            with log.open('w', encoding='utf-8') as out:
                processes[side] = launch('s7-console', side, config, out)
            if side == 'server':
                while 'Done (' not in log.read_text('utf-8', errors='replace'):
                    if processes[side].poll() is not None or time.monotonic() > deadline:
                        raise RuntimeError('server startup failed')
                    time.sleep(.5)
        while time.monotonic() < deadline:
            for side, process in processes.items():
                if process.poll() not in [None, 0]:
                    raise RuntimeError('failed: ' + side)
            if all(processes[s].poll() == 0 for s in ['client', 'observer']):
                break
            time.sleep(.5)
        for side in ['client', 'observer']:
            marker = 'S7 CONTROLS PASS' if controls else 'S7 FILM PASS'
            assert marker in (OUTPUT / (side + '.log')).read_text('utf-8', errors='replace'), side
            assert len(list((OUTPUT / side / 'screenshots').glob('*.png'))) == (1 if controls else 840)
        print('S7 TCP CONTROLS PASS' if controls else 'S7 TCP FILM PASS', flush=True)
    finally:
        for side in ['observer', 'client', 'server']:
            close(processes.get(side))
    if not controls:
        export(OUTPUT)


if __name__ == '__main__':
    run()
