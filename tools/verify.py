"""Check the engine contract before compiling Ururu UI."""
import re
import sys
from pathlib import Path
from xml.etree import ElementTree
from zipfile import ZipFile

manifest = ElementTree.parse('app/src/main/AndroidManifest.xml').getroot()
version = manifest.attrib['{http://schemas.android.com/apk/res/android}versionName']
if not re.fullmatch(r'[0-9]+(?:[.][0-9]+)+', version):
    raise ValueError('Invalid Android version name')
Path(sys.argv[2]).write_text(
    'package app.ururu.ui;\npublic final class BuildInfo {\n'
    f'    public static final String VERSION = "{version}";\n'
    '}\n'
)
with ZipFile(sys.argv[1]) as engine:
    for asset in ('term_of_service.html', 'privacy_policy.html', 'zerorigin.webp'):
        if engine.read('assets/' + asset) != (Path('app/src/main/assets') / asset).read_bytes():
            raise ValueError(f'Stale asset: {asset}')
    for name in ('classes.dex', 'classes2.dex'):
        data = engine.read(name)
        if b'Lapp/ururu/ui/BuildInfo;' not in data:
            raise ValueError(f'Missing version binding in {name}')
        for prompt in (b'last_rate_dialog', b'clone_rate_interval', b'quit_rating_random',
                       b'notification-prompt-check', b'guide_quick_switch_times',
                       b'shown_after_first_clone_paywall', b'clone_limit_more_options', b'storage-premium-preview',
                       b'clone_limit_paywall_\x00', b'app_start_paywall',
                       b'clone_limit_paywall_first_count', b'conf_clone_limit_strategy',
                       b'conf_clone_limit_threshold', b'home_ad_refresh_interval_s', b'product_adfree_expire',
                       b'applock_preload_interval', b'conf_icon_ad', b'admob-init'):
            if prompt in data:
                raise ValueError(f"Unexpected automatic prompt in {name}: {prompt}")
        if name == 'classes2.dex':
            for hook in (b'Lapp/ururu/ui/Dashboard;', b'Lapp/ururu/ui/Updates;'):
                if hook not in data:
                    raise ValueError(f"Missing {hook.decode()} hook")
