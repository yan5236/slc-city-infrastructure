"""在上海地图的独立副本上启动专服、两位赛车手，连续录制主客户端游戏画面与原声。"""
import argparse
import copy
import json
import re
import shutil
import socket
import statistics
import subprocess
import time
from pathlib import Path
from verify_network import ROOT, launch, close

TARGET = '1.21.11-neoforge'
VERSION = ROOT / 'versions' / TARGET
BASE = VERSION / 'build/vehicle-test'


def chapters(folder, marks, log):
    """用实际操作帧和车速日志定位章节，作为 MP4 元数据写入，不裁剪、叠字或替换游戏画面。"""
    drive = [(int(tick), int(v), float(angle)) for tick, v, angle in
             re.findall(r'S7 DRIVER (\d+) .*?\) (\d+) ([\d.-]+)', log)]
    points = [(0, '车辆工具和部署'), (150, '性能改装与三维预览'), (365, '回收和我的车辆'),
              (536, '入座和双车发车'), (804, '上海国际赛车场')]
    for title, ticks in [('过弯漂移', [t for t, _, a in drive if abs(a) > 7]),
                         ('长直道', [t for t, v, _ in drive if v >= 300]),
                         ('冲线和刹停', [t for t, v, _ in drive if t > 1500 and v == 0])]:
        if ticks:
            points.append((ticks[0] - (160 if title.startswith('冲线') else 25), title))
    lines = [';FFMETADATA1']
    times = [(next((ns//1000000 for _, ns, _, tick in marks if tick >= start), None), label)
             for start, label in sorted(points)]
    times = [(ms, label) for ms, label in times if ms is not None]
    for i, (ms, label) in enumerate(times):
        end = times[i+1][0] if i+1 < len(times) else marks[-1][1]//1000000
        if end > ms:
            lines.extend(['[CHAPTER]', 'TIMEBASE=1/1000', f'START={ms}', f'END={end}', f'title={label}'])
    path = folder / 'chapters.txt'
    path.write_text('\n'.join(lines) + '\n', encoding='utf8')
    return path


def export(folder):
    """核对每个实录帧号和音轨，用实际单调时钟重采样为 30 fps，保留卡顿、等待与全部操作。"""
    log = (folder / 'client.log').read_text('utf-8', errors='replace')
    match = re.search(r'S7 FILM PASS frames=(\d+)', log)
    marks = [tuple(map(int, row)) for row in re.findall(r'S7 REC (\d+) (\d+) (\d+) (\d+)', log)]
    if not match or len(marks) != int(match[1]) or not (folder / 'finish.txt').is_file():
        raise RuntimeError('实录缺少结束标记')
    frames = sorted((folder / 'client/screenshots').glob('*.png'))
    if [f.name for f in frames] != [f'{i:06d}.png' for i in range(len(marks))]:
        raise RuntimeError('帧缓冲文件缺失')
    if not all(i == m[0] and m[2] > 68 for i, m in enumerate(marks)):
        raise RuntimeError('混音或时间戳缺失')
    offset = statistics.median((pos-68)/192000-ns/1e9 for _, ns, pos, _ in marks)
    (folder / 'frames.csv').write_text('frame,nanoseconds,audio_bytes,tick\n' + ''.join(
        ','.join(map(str, m))+'\n' for m in marks), encoding='utf8')
    output = folder / 'S7-Shanghai.mp4'
    command = ['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-framerate', '30',
               '-c:v', 'png', '-i', '-', '-ss', str(max(0, offset)), '-i', str(folder / 'client/sound.wav'),
               '-f', 'ffmetadata', '-i', str(chapters(folder, marks, log)), '-map_chapters', '2',
               '-map', '0:v', '-map', '1:a', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '16',
               '-threads', '6', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '192k', '-movflags',
               '+faststart', '-t', str(marks[-1][1]/1e9+1/30), str(output)]
    with subprocess.Popen(command, stdin=subprocess.PIPE) as ff:
        n = 0
        for i, frame in enumerate(frames):
            until = round(marks[i+1][1]*30/1e9) if i+1 < len(marks) else n+1
            if n >= until:
                continue
            data = frame.read_bytes()
            while n < until:
                ff.stdin.write(data)
                n += 1
        ff.stdin.close()
        if ff.wait():
            raise RuntimeError('编码失败')
    subprocess.run(['ffmpeg', '-v', 'error', '-xerror', '-i', str(output), '-f', 'null', '-'], check=True)
    print(output, flush=True)


def configure(root, source, port):
    """仅复制本地赛道地形和世界设置，不携带玩家档案、命令方块执行权限或其他用户实体。"""
    if 'eula=true' not in (VERSION / 'run/server/eula.txt').read_text('utf-8-sig').splitlines():
        raise RuntimeError('本机测试服务端缺少 EULA 同意记录')
    config = json.loads((ROOT / '.local' / f'network-launch-{TARGET}.json').read_text('utf8'))
    config['observer'] = copy.deepcopy(config['client'])
    args = Path(config['client']['command'][-1][1:]).read_text('utf-8')
    run_args = root / 'client.args'
    run_args.write_text(re.sub(r'127\.0\.0\.1:\d+', f'127.0.0.1:{port}', args), encoding='utf-8')
    for side in ['server', 'client', 'observer']:
        directory = root / side
        directory.mkdir()
        cfg = config[side]
        cfg['directory'] = str(directory)
        cfg['command'][1:1] = ['-Ds7.race=true', '-Xmx' + ('2048m' if side == 'observer' else '3072m')]
        if side == 'server':
            world = directory / 'world'
            world.mkdir()
            shutil.copyfile(source / 'level.dat', world / 'level.dat')
            shutil.copytree(source / 'region', world / 'region')
            (directory / 'eula.txt').write_text('eula=true\n')
            (directory / 'server.properties').write_text(
                f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nlevel-name=world\n'
                'view-distance=9\nsimulation-distance=4\nmax-players=2\nspawn-protection=0\n'
                'enable-command-block=false\ndifficulty=peaceful\ngamemode=creative\nmax-tick-time=120000\n')
        else:
            cfg['command'][-1] = '@' + str(run_args)
            if side == 'observer':
                cfg['command'].insert(1, '-DparkingNetworkObserver=true')
            (directory / 'options.txt').write_text(
                'onboardAccessibility:false\ntutorialStep:none\nguiScale:2\nlang:zh_cn\nsoundCategory_music:0.0\n'
                'soundCategory_master:0.85\npauseOnLostFocus:false\nparticles:0\n')
            ini = directory / 'mix.ini'
            ini.write_text('[general]\ndrivers=wave\nfrequency=48000\nchannels=stereo\nsample-type=int16\n'
                           f'[wave]\nfile={(directory / "sound.wav").as_posix()}\n')
            cfg['environment']['ALSOFT_CONF'] = str(ini)
    return config


def race(source):
    """在回环地址上运行三个独立进程，任意一端断言失败或超时都停止本次测试并保留原始证据。"""
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    root = BASE / ('race-' + str(time.time_ns()))
    root.mkdir(parents=True)
    print(root, flush=True)
    config = configure(root, source, port)
    processes = {}
    deadline = time.monotonic() + 450
    try:
        for side in ['server', 'client', 'observer']:
            log = root / (side + '.log')
            with log.open('w', encoding='utf-8') as out:
                processes[side] = launch('s7-race', side, config, out)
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
            if 'S7 FILM PASS' not in (root / (side + '.log')).read_text('utf-8', errors='replace'):
                raise RuntimeError('missing completion: ' + side)
        if 'S7 SHANGHAI PASS' not in (root / 'finish.txt').read_text('utf-8'):
            raise RuntimeError('无完整圈速')
    finally:
        for side in ['observer', 'client', 'server']:
            close(processes.get(side))
    export(root)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--world', type=Path)
    parser.add_argument('--export', type=Path)
    options = parser.parse_args()
    if options.export:
        export(options.export)
    else:
        race(options.world or next((VERSION / 'run/client/saves').glob('F1上海国际赛车场*')))
