"""在独立 Windows 桌面启动测试客户端。不激活桌面，不发送系统输入，OpenAL 只写文件。"""
from pathlib import Path
import ctypes as c, ctypes.wintypes as w, os, sys, subprocess, json, time, uuid, msvcrt, socket, argparse
ROOT=Path(__file__).resolve().parents[1]
LOCAL=ROOT/'.local'
GAME=ROOT/'versions/1.21.11-neoforge/build'

class Startup(c.Structure):
    _fields_=[('cb',w.DWORD),('reserved',w.LPWSTR),('desktop',w.LPWSTR),('title',w.LPWSTR),('xy',w.DWORD*7),('flags',w.DWORD),('show',w.WORD),('cbReserved',w.WORD),('ptr',w.LPVOID),('stdin',w.HANDLE),('stdout',w.HANDLE),('stderr',w.HANDLE)]
class Process(c.Structure):
    _fields_=[('process',w.HANDLE),('thread',w.HANDLE),('pid',w.DWORD),('tid',w.DWORD)]

def isolated(cfg,args,folder):
    """在随机命名的隐藏桌面运行单个 Java 进程，失败即终止本次测试，不在用户桌面重试。"""
    u=c.WinDLL('user32',use_last_error=True)
    k=c.WinDLL('kernel32',use_last_error=True)
    u.CreateDesktopW.restype=w.HANDLE
    u.CloseDesktop.argtypes=[w.HANDLE]
    k.CloseHandle.argtypes=[w.HANDLE]
    k.WaitForSingleObject.argtypes=[w.HANDLE,w.DWORD]
    k.GetExitCodeProcess.argtypes=[w.HANDLE,c.POINTER(w.DWORD)]
    k.TerminateProcess.argtypes=[w.HANDLE,w.UINT]
    name='SLCVehicle_'+uuid.uuid4().hex
    desktop=u.CreateDesktopW(name,None,None,0,0x000F00FF,None)
    if not desktop:raise c.WinError(c.get_last_error())
    si=Startup()
    si.cb=c.sizeof(si);si.desktop=name;si.flags=0x101;si.show=0
    proc=Process()
    try:
        with (folder/'game.log').open('wb') as out,open(os.devnull,'rb') as inp:
            si.stdout=si.stderr=msvcrt.get_osfhandle(out.fileno())
            si.stdin=msvcrt.get_osfhandle(inp.fileno())
            for h in [si.stdout,si.stdin]:os.set_handle_inheritable(h,True)
            command=c.create_unicode_buffer(subprocess.list2cmdline([cfg['command'][0],'@'+str(args)]))
            if not k.CreateProcessW(cfg['command'][0],command,None,None,True,0x08000000,None,str(folder),c.byref(si),c.byref(proc)):
                raise c.WinError(c.get_last_error())
            k.CloseHandle(proc.thread)
            print('Isolated desktop',name,'PID',proc.pid,flush=True)
            if k.WaitForSingleObject(proc.process,225000)!=0:
                k.TerminateProcess(proc.process,2)
                k.CloseHandle(proc.process)
                raise TimeoutError(folder)
            status=w.DWORD()
            if not k.GetExitCodeProcess(proc.process,c.byref(status)):raise c.WinError(c.get_last_error())
            k.CloseHandle(proc.process)
    finally:
        u.CloseDesktop(desktop)
    return status.value


def client(lang,folder,r3=False,port=None):
    """创建一次性世界、选项和音频回环文件，用完整的终点断言判断成功，避免提前退出被视为通过。"""
    duo=port is not None
    folder.mkdir(parents=True)
    print(folder,flush=True)
    (folder/'config').mkdir()
    (folder/'config/fml.toml').write_text('earlyWindowControl=false\n',encoding='utf8')
    (folder/'options.txt').write_text('onboardAccessibility:false\ntutorialStep:none\nguiScale:2\nlang:'+lang+'\nsoundCategory_music:0\nsoundCategory_master:1.0\npauseOnLostFocus:false\nfullscreen:false\n',encoding='utf8')
    ini=folder/'mix.ini'
    ini.write_text('[general]\ndrivers=wave\nfrequency=48000\nchannels=stereo\nsample-type=int16\n[wave]\nfile='+(folder/'sound.wav').as_posix()+'\n',encoding='utf8')
    cfg=json.loads((LOCAL/'network-launch-1.21.11-neoforge.json').read_text(encoding='utf8'))['client']
    os.environ.update(cfg['environment'])
    os.environ['ALSOFT_CONF']=str(ini)
    os.environ['ALSOFT_DRIVERS']='wave'
    if r3:os.environ['S7_R3']='1'
    parts=['-Dvehicle.offscreen=true','-Xmx2600m','-XX:ActiveProcessorCount=6','-Djava.awt.headless=true']
    if duo:
        parts+=['-Ds7.console=true','-Dvehicle.duo=true']
        if folder.name=='observer':parts.append('-DparkingNetworkObserver=true')
        else:
            from film_s7_console import demo
            demo(folder/'Vehicle-Music')
    elif not r3:parts.append('-Dvehicle.s12=true')
    for arg in cfg['command'][1:]:
        if arg.startswith('@'):
            parts.append(Path(arg[1:]).read_text(encoding='utf-8-sig').split('# User Supplied Program Arguments')[0])
        else:parts.append('"'+arg.replace('\\','\\\\').replace('"','\\"')+'"')
    args=folder/'launch.args'
    args.write_text('\n'.join(parts),encoding='utf8')
    if 'quickPlay' in args.read_text(encoding='utf8'):raise RuntimeError('Unexpected quickPlay target')
    if duo:
        with args.open('a',encoding='utf8') as f:
            f.write('\n--quickPlayMultiplayer\n127.0.0.1:'+str(port)+'\n')
            if folder.name=='observer':f.write('--username\nParkingObserver\n')
    status=isolated(cfg,args,folder)
    log=(folder/'game.log').read_text('utf8',errors='replace')
    marker='S7 R3 PASS passenger restored without driver' if r3 else 'S12 DUO PASS' if duo else 'S12 ALL PASS'
    if status or marker not in log or 'Failed to process a synchronized task' in log:
        raise RuntimeError(folder/'game.log')
    print(marker,flush=True)


def network():
    """基于已有测试服授权创建回环专服，分别在两个隐藏桌面验证跨语言音乐、换座和后窗同步。"""
    from verify_network import launch,close
    from film_s7_console import VERSION,TARGET
    if 'eula=true' not in (VERSION/'run/server/eula.txt').read_text('utf-8-sig').splitlines():
        raise RuntimeError('No existing test server EULA acceptance')
    folder=VERSION/'build/vehicle-test'/('duo-s12-'+str(time.time_ns()))
    print(folder,flush=True)
    server=folder/'server'
    server.mkdir(parents=True)
    with socket.socket() as s:
        s.bind(('127.0.0.1',0))
        port=s.getsockname()[1]
    (server/'eula.txt').write_text('eula=true\n')
    (server/'server.properties').write_text(
          f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nlevel-type=minecraft:flat\n'
          'view-distance=4\nsimulation-distance=3\nmax-players=2\ngenerate-structures=false\n'
          'difficulty=peaceful\ngamemode=creative\nspawn-protection=0\n'
          'generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},'
          '{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains"}\n')
    config=json.loads((LOCAL/f'network-launch-{TARGET}.json').read_text('utf8'))
    cfg=config['server']
    cfg['directory']=str(server)
    cfg['command'][1:1]=['-Ds7.console=true','-Dvehicle.duo=true','-XX:ActiveProcessorCount=3','-Xmx1900m']
    with (folder/'server.log').open('w') as stream:
        proc=launch('s12-connection','server',config,stream)
    try:
        until=time.monotonic()+140
        latest=server/'logs/latest.log'
        while not latest.exists() or 'Done (' not in latest.read_text('utf8',errors='replace'):
            if time.monotonic()>until or proc.poll() is not None:raise RuntimeError('server unavailable')
            time.sleep(.8)
        clients=[]
        for side,lang in [('client','zh_cn'),('observer','en_us')]:
            clients.append(subprocess.Popen([sys.executable,str(Path(__file__).resolve()),lang,'--peer',str(folder/side),str(port)],creationflags=subprocess.CREATE_NO_WINDOW))
        result=[p.wait() for p in clients]
        if result!=[0,0]:raise RuntimeError(result)
        print('S12 TWO CLIENTS PASS',flush=True)
    finally:
        close(proc)


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('lang',choices=['zh_cn','en_us'],nargs='?',default='zh_cn')
    modes=parser.add_mutually_exclusive_group()
    modes.add_argument('--duo',action='store_true')
    modes.add_argument('--r3',action='store_true')
    modes.add_argument('--peer',nargs=2,help=argparse.SUPPRESS)
    options=parser.parse_args()
    if 'OffscreenInputMixin' not in (GAME/'resources/main/slcatcityfacilities.vehicle.mixins.json').read_text():
        raise RuntimeError('Compile with -PvehicleTest -PvehicleNetwork first')
    if options.duo:network()
    elif options.peer:client(options.lang,Path(options.peer[0]),port=int(options.peer[1]))
    else:client(options.lang,GAME/'vehicle-test'/('s12-'+options.lang+'-'+str(time.time_ns())),options.r3)
