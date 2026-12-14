"""核对迁移单一素材来源以及目标 JAR 的真实内容，不将骨架包当作业务产物。"""
import hashlib
import json
import struct
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def digest(data):
    """计算原始字节哈希，不通过重新编码掩盖图片或资源内容变化。"""
    return hashlib.sha256(data).hexdigest()


def verify_source():
    """逐文件核对模型制作源和所有规范资源，任何丢失或修改均明确失败。"""
    manifest = json.loads((ROOT / 'docs/migration-source.json').read_text(encoding='utf-8-sig'))
    assets = [row for row in manifest['files'] if row['path'].startswith(('models/', 'src/main/resources/'))]
    for row in assets:
        assert digest((ROOT / row['path']).read_bytes()) == row['sha256'], row['path']
    print(f'PASS renamed source: {len(assets)} model/resource files match docs/migration-source.json (based on {manifest["commit"]})')
    return assets


def verify_vehicles(archive, target):
    """验证车辆代码、客户端注入、车型资源和解码库实际进入目标包，拒绝录制及测试夹具。"""
    names = set(archive.namelist())
    prefix = 'top/nanhaiblog/slcatcityfacilities/vehicle/'
    target_id = target['id']
    for cls in ('Car', 'CarClient', 'CarMotion', 'CarRender', 'VehicleBatch', 'VehiclePackets',
                'VehicleClientPackets', 'VehicleEvents', 'DeckClient', 'CarControls', 'Garage',
                'SeatScreen', 'MotorPool', 'TuningScreen', 'Workshop', 'RoadLights', 'CircuitHeat'):
        assert prefix + cls + '.class' in names, (target_id, cls)
    for fixture in ('DriveFilm', 'TuneChecks', 'VehicleChecks', 'S12Checks', 'RaceServer', 'mixin/OffscreenInputMixin'):
        assert prefix + fixture + '.class' not in names, (target_id, fixture)
    config = 'slcatcityfacilities.vehicle.mixins.json'
    mixins = json.loads(archive.read(config))
    for cls in mixins['mixins'] + mixins['client']:
        assert prefix + 'mixin/' + cls + '.class' in names, (target_id, cls)
    legacy = target['minecraft'] in ('1.20.1', '1.20.4', '1.21.1')
    root = ROOT / 'src/vehicle/resources'
    base = json.loads((root / config).read_text(encoding='utf-8'))
    common = base['mixins'] + (['RiderInputAccess'] if legacy else [])
    client = base['client'] + ['VehiclePixels' if legacy else 'LampStateMixin']
    assert sorted(mixins['mixins']) == sorted(common), (target_id, 'vehicle common mixins')
    assert sorted(mixins['client']) == sorted(client), (target_id, 'vehicle client mixins')
    assert (prefix + 'LegacyGpu.class' in names) == legacy, target_id
    if target['loader'] == 'fabric':
        metadata = json.loads(archive.read('fabric.mod.json'))
        assert config in metadata['mixins'], target_id
        nested = [entry['file'] for entry in metadata.get('jars', [])]
    else:
        assert config in archive.read('META-INF/neoforge.mods.toml').decode(), target_id
        nested = [entry['path'] for entry in json.loads(archive.read('META-INF/jarjar/metadata.json'))['jars']]
    assert any('jlayer' in name.lower() and name in names for name in nested), (target_id, nested)
    for path in root.rglob('*'):
        if path.is_file() and path.name != config:
            name = path.relative_to(root).as_posix()
            assert digest(archive.read(name)) == digest(path.read_bytes()), (target_id, name)


def verify_target(target, assets):
    """核对目标业务包的类、资源和入口，并断言 NeoForge 以构建版本为下限、游戏版本精确匹配。"""
    target_id = target['id']
    jars = list((ROOT / 'versions' / target_id / 'build/libs').glob('slcatcityfacilities-*-1.0.0.jar'))
    assert len(jars) == 1, (target_id, 'Expected one current release jar', jars)
    with zipfile.ZipFile(jars[0]) as archive:
        names = set(archive.namelist())
        verify_vehicles(archive, target)
        prefix = 'top/nanhaiblog/slcatcityfacilities/'
        for required in ['control/SignalEntity.class', 'control/ControllerEntity.class',
                         'control/CompiledTiming.class', 'group/GroupCatalog.class',
                         'network/ConfigNetworking.class', 'client/EditorSession.class',
                         'item/PairedSignalItem.class', 'block/PoleSignalBlock.class',
                         'barrier/BarrierBlock.class', 'barrier/BarrierPartBlock.class',
                         'barrier/BarrierEntity.class', 'barrier/BarrierAssembly.class',
                         'recognizer/RecognizerBlock.class', 'recognizer/RecognizerEntity.class',
                         'client/RecognizerRenderer.class', 'client/ModelVariantScreen.class',
                         'parking/ParkingCards.class', 'parking/CardAccess.class', 'item/ParkingCardItem.class', 'client/ParkingCardScreen.class',
                         'parking/ParkingRate.class', 'parking/ParkingPayments.class', 'parking/ParkingCurrencies.class',
                         'client/ParkingBillingScreen.class', 'mixin/ParkingClockMixin.class', 'parking/ParkingStorage.class', 'parking/ParkingServerBlock.class', 'parking/VehiclePlates.class',
                         'barrier/GateTraffic.class', 'client/ParkingServerScreen.class', 'item/PlateConfiguratorItem.class',
                         'model/ModelVariantTarget.class', 'item/AngleRotatorItem.class', 'item/ModelTransformerItem.class',
                         'barrier/BarrierRodBlock.class', 'barrier/BarrierHingeBlock.class', 'client/BarrierRenderer.class']:
            assert prefix + required in names, (target_id, required)
        classes = [name for name in names if name.endswith('.class')]
        for name in classes:
            magic, minor, major = struct.unpack('>IHH', archive.read(name)[:8])
            assert magic == 0xCAFEBABE and major == target['java'] + 44, (target_id, name, major)
            assert not any(marker in name for marker in ['GameTests', 'ClientModelTests', 'ClientChecks',
                           'NetworkFixture', 'NetworkServerCheck', 'NetworkClientCheck', 'NetworkNeo', 'NetworkFabric',
                           'ParkingCardGameChecks', 'ParkingCardChecks', 'ParkingBillingGameChecks', 'ParkingBillingChecks', 'ParkingNetworkServer', 'ParkingNetworkClient', 'ParkingNetworkObserver', 'ParkingChecks',
                           'SignalLightingProbe', 'ModelParts26', 'LegacyRenderBuffers', 'ControlClientTests',
                           'FolderBrowserClientTests', 'SignalLightingChecks', 'FabricLightingChecks', 'LegacyModelAccess', 'LegacyGameAssertions', 'LegacyGamePlayers', 'GameTestPlayers', 'TimingChecks', 'CatalogChecks', 'ModernScreenCaptures']), (target_id, name)
        assert not any(name.endswith('.bbmodel') for name in names), target_id
        assert not any('/SkeletonBootstrap' in name for name in names), target_id
        for row in assets:
            if not row['path'].startswith('src/main/resources/'):
                continue
            resource = row['path'][len('src/main/resources/'):]
            if target['minecraft'] in ['1.20.1', '1.20.4'] and resource.startswith('data/'):
                resource = resource.replace('/loot_table/', '/loot_tables/').replace('/tags/block/', '/tags/blocks/')
            assert resource in names, (target_id, resource)
            if target_id == '1.21.1-neoforge' and resource.startswith('assets/slcatcityfacilities/models/'):
                original = json.loads((ROOT / row['path']).read_text(encoding='utf-8'))
                original.pop('loader', None)
                assert json.loads(archive.read(resource)) == original, (target_id, resource)
            elif target['loader'] == 'neoforge' or not resource.endswith('.json'):
                assert digest(archive.read(resource)) == row['sha256'], (target_id, resource)
        opposite = 'neoforge' if target['loader'] == 'fabric' else 'fabric'
        assert not any(f'/platform/{opposite}/' in name or f'/client/{opposite}/' in name for name in names), target_id
        if target['loader'] == 'fabric':
            assert 'META-INF/neoforge.mods.toml' not in names
            metadata = json.loads(archive.read('fabric.mod.json'))
            assert metadata['name'] == 'slcat的城市设施', (target_id, metadata['name'])
            assert metadata['id'] == 'slcatcityfacilities' and metadata['version'] == '1.0.0'
            assert metadata['depends']['minecraft'] == '=' + target['minecraft']
            assert 'fabric-gametest' not in metadata['entrypoints']
            for entries in metadata['entrypoints'].values():
                for entry in entries:
                    assert entry.replace('.', '/') + '.class' in names, entry
        else:
            assert 'fabric.mod.json' not in names
            metadata = archive.read('META-INF/neoforge.mods.toml').decode()
            assert f'versionRange="[{target["loaderVersion"]},)"' in metadata, target_id
            assert f'versionRange="[{target["minecraft"]}]"' in metadata
            assert '${' not in metadata
            assert 'displayName="slcat的城市设施"' in metadata, target_id
    print(f'PASS {target_id}: {len(classes)} business classes, source assets verified, no test entrypoints')


def main():
    """默认检查全部目标；可显式列出本轮已构建目标，但不会将未检查目标标为通过。"""
    targets = json.loads((ROOT / 'targets.json').read_text(encoding='utf-8-sig'))
    selected = set(sys.argv[1:])
    assert selected <= {target['id'] for target in targets}, selected
    assets = verify_source()
    for target in targets:
        if not selected or target['id'] in selected:
            verify_target(target, assets)


if __name__ == '__main__':
    main()
