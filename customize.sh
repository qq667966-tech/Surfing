#!/bin/sh

SKIPUNZIP=1
ASH_STANDALONE=1
MIN_KSU_VER=10670; KSU_DIR_VER=10683
LANG_EN=false
TEMP_ROOT_MODE=false

CURRENT_MODULES_DIR="/data/adb/modules"
magisk -v | grep -q lite && abort "Error: Magisk Lite is no longer supported. Please use standard Magisk / KernelSU / APatch"

SURFING_PATH="$CURRENT_MODULES_DIR/Surfing"
BOX_BLL_PATH="/data/adb/box_bll"
BIN_PATH="$BOX_BLL_PATH/bin"

SCRIPTS_PATH="$BOX_BLL_PATH/scripts"
NET_PATH="/data/misc/net"
CTR_PATH="/data/misc/net/rt_tables"
CONFIG_FILE="$BOX_BLL_PATH/clash/config.yaml"
BACKUP_FILE="$BOX_BLL_PATH/clash/proxies/subscribe_urls_backup.txt"
INSTALL_DIR="/data/app"
HOSTS_FILE="$BOX_BLL_PATH/clash/etc/hosts"
HOSTS_PATH="$BOX_BLL_PATH/clash/etc"
HOSTS_BACKUP="$BOX_BLL_PATH/clash/etc/hosts.bak"
SURFING_TILE_ZIP="$MODPATH/SurfingTile.zip"
SURFING_APP_APK="$MODPATH/SurfingAllInOne.apk"
SURFING_APP_VERSION_FILE="$MODPATH/SurfingAllInOne.version"

[ "$BOOTMODE" != true ] && abort "Error: Please install via Magisk Manager / KernelSU Manager / APatch"; [ "$KSU" = true ] && [ "$KSU_VER_CODE" -lt "$MIN_KSU_VER" ] && abort "Error: Please update your KernelSU Manager version"; [ "$KSU" = true ] && [ "$KSU_VER_CODE" -lt "$KSU_DIR_VER" ] && service_dir="/data/adb/ksu/service.d" || service_dir="/data/adb/service.d"

[ ! -d "$service_dir" ] && mkdir -p "$service_dir"; unzip -qo "${ZIPFILE}" -x 'META-INF/*' -d "$MODPATH"

init_busybox_toolchain() { chmod 755 "$BIN_PATH/busybox" && (cd "$BIN_PATH" && find . -type l -delete && ./busybox --install -s . && /system/bin/rm -f mkdir); }

run_watch() { nohup inotifyd "${SCRIPTS_PATH}/$1" "$2" >/dev/null 2>&1 & }

print_lang() { [ "$LANG_EN" = true ] && ui_print "$2" || ui_print "$1"; }

choose_volume_key() {
  timeout_seconds=10
  line=$(timeout $timeout_seconds getevent -ql | awk '/KEY_VOLUME/ {print; exit}')
  if [ -z "$line" ]; then
      print_lang "未检测到输入，执行默认操作..." "No input detected. Running default option..."
      return 1
  fi
  if echo "$line" | grep -q "KEY_VOLUMEUP"; then
      return 0
  else
      return 1
  fi
}

choose_language() {
  ui_print "*********************************"
  ui_print "请选择安装日志语言 / Choose language:"
  ui_print "音量上键 / Vol Up: 中文 (Chinese)"
  ui_print "音量下键 / Vol Down: English"
  ui_print "*********************************"
  ui_print "请在 10 秒内按下音量键 / Please press Vol Key in 10s..."
  if choose_volume_key; then
    LANG_EN=false
    ui_print "已选择: 中文"
  else
    LANG_EN=true
    ui_print "Selected: English"
  fi
  ui_print " "
}

choose_temp_root_mode() {
  print_lang "当前是否为临时 Root 环境？" "Is this a temporary Root environment?"
  print_lang "音量上键: 是 (立即在当前会话启动)" "Volume Up: Yes (start immediately in this session)"
  print_lang "音量下键: 否 (标准安装 重启后生效)" "Volume Down: No (standard install, requires reboot)"
  print_lang "请等待输入 (10s)..." "Waiting for input (10s)..."
  if choose_volume_key; then
    TEMP_ROOT_MODE=true
    print_lang "已选择: 临时 Root 模式" "Selected: temporary Root mode"
  else
    TEMP_ROOT_MODE=false
    print_lang "已选择: 标准安装模式" "Selected: standard install mode"
  fi
  ui_print " "
}







install_allinone_apk() {
  if [ -f "$SURFING_APP_APK" ]; then
    print_lang "正在安装 Surfing All-in-One APP（与原版并存过渡，验收后再卸原版）..." "Installing Surfing All-in-One APP..."
    if pm install -r "$SURFING_APP_APK"; then
      print_lang "安装成功。首次打开请点「申请 root 授权」并允许，或去管理器超级用户列表开启。" "Installed. Grant root on first launch."
    else
      print_lang "APP 安装失败，原版保持不变，请手动安装模块内 APK。" "App install failed; old app kept."
    fi
  else
    print_lang "未找到 Surfing All-in-One APK 文件." "Surfing All-in-One APK not found."
  fi
}





sync_version_from_module_prop() {
  dst_prop="$CURRENT_MODULES_DIR/Surfing/module.prop"
  if [ -f "$MODPATH/module.prop" ] && [ -d "$CURRENT_MODULES_DIR/Surfing" ]; then
    cp -f "$MODPATH/module.prop" "$dst_prop"
  fi
}

choose_to_umount_hosts_file() {
  print_lang "是否挂载 hosts 文件到系统？" "Mount the hosts file to the system?"
  print_lang "音量上键: 挂载" "Volume Up: Mount"
  print_lang "音量下键: 卸载 (恢复默认)" "Volume Down: Uninstall default"
  print_lang "请等待输入 (10s)..." "Waiting for input (10s)..."
  if choose_volume_key; then
    print_lang "Hosts 文件已挂载." "Hosts file mounted."
  else
    print_lang "Hosts 文件卸载完成." "Uninstalling hosts file is complete."
    rm -f "$HOSTS_FILE"
  fi
}



choose_language

if [ ! -d "$BOX_BLL_PATH" ]; then
  choose_temp_root_mode
fi

sync_version_from_module_prop
    if [ -d "$BOX_BLL_PATH" ]; then
      print_lang "正在更新模块..." "Updating module..."
      ui_print "↴"

      install_allinone_apk
      cp -f "$MODPATH/box_bll/bin/busybox" "$BIN_PATH/busybox" && init_busybox_toolchain
      cp -f "$MODPATH/box_bll/bin/curl" "$BIN_PATH/curl"

      if pm path "com.github.surfing" >/dev/null 2>&1; then
        CORE_HASH=$(grep '^version=' "$MODPATH/module.prop" | sed 's/.*(//; s/).*//; s/.*-//')
        [ -n "$CORE_HASH" ] && {
          SYNC_DATA=$(settings get global surfing_sync_data 2>/dev/null)
          case "$SYNC_DATA" in
            ""|null) ;;
            *)
              NOW_TS=$(date +%s)
              settings put global surfing_sync_data "$(echo "$SYNC_DATA" | sed "s|^ID=[0-9]*|ID=$NOW_TS|; s|version=[^|]*|version=$CORE_HASH|")"
              ;;
          esac
        }
      fi

      [ -f "$HOSTS_FILE" ] && cp -f "$HOSTS_FILE" "$HOSTS_BACKUP"
      mkdir -p "$HOSTS_PATH" && touch "$HOSTS_FILE"

      cp "$BOX_BLL_PATH/clash/config.yaml" "$BOX_BLL_PATH/clash/config.yaml.bak" 2>/dev/null
      if [ ! -f "$BOX_BLL_PATH/clash/config.yaml" ]; then
        cp -f "$MODPATH/box_bll/clash/config.yaml" "$BOX_BLL_PATH/clash/"
      else
        print_lang "已保留现有 config.yaml，不覆盖订阅与节点。" "Existing config.yaml preserved."
      fi
      cp -f "$MODPATH/box_bll/clash/config.yaml" "$MODPATH/default_config.yaml"
      
      cp "$BOX_BLL_PATH/scripts/box.config" "$BOX_BLL_PATH/scripts/box.config.bak"
      cp -f "$MODPATH/box_bll/scripts/"* "$BOX_BLL_PATH/scripts/"

      OLD_CONFIG="$BOX_BLL_PATH/scripts/box.config.bak"; NEW_CONFIG="$BOX_BLL_PATH/scripts/box.config"
      [ -f "$OLD_CONFIG" ] && {
        print_lang "正在迁移网络服务控制设置..." "Migrating network service control settings..."
        TMP_CONFIG="${NEW_CONFIG}.tmp"; cp -f "$NEW_CONFIG" "$TMP_CONFIG"
        VARS="enable_network_service_control bypass_via_iptables enable_cellular_proxy enable_wifi_proxy enable_ssid_filter enable_mac_filter use_wifi_list_mode blacklist_wifi_macs whitelist_wifi_macs blacklist_wifi_ssids whitelist_wifi_ssids ap_list enable_ap_proxy ap_bypass_dns gid_list user_packages_list proxy_mode proxy_method ipv6 ipv6_disable_exclude"
        for var in $VARS; do
          val=$(grep "^${var}=" "$OLD_CONFIG" | cut -d'=' -f2-)
          [ -n "$val" ] && sed "s@^${var}=.*@${var}=${val}@" "$TMP_CONFIG" > "${TMP_CONFIG}.bak" && mv -f "${TMP_CONFIG}.bak" "$TMP_CONFIG"
        done
        for iface in "swlan+" "softap+"; do
          grep "^ap_list=" "$TMP_CONFIG" | grep -qF "$iface" || sed -i "s@^ap_list=(\(.*\))@ap_list=(\1 \"${iface}\")@" "$TMP_CONFIG"
        done
        mv -f "$TMP_CONFIG" "$NEW_CONFIG"
        print_lang "设置迁移成功." "Settings migrated successfully."
      }

      [ -f "$BOX_BLL_PATH/block.list" ] || echo "com.mobiletools.systemhelper" > "$BOX_BLL_PATH/block.list"


      for pid in $(pidof inotifyd); do grep -qE "box.inotify|net.inotify|ctr.inotify" "/proc/$pid/cmdline" 2>/dev/null && kill "$pid"; done

      run_watch "box.inotify" "$HOSTS_PATH"; run_watch "box.inotify" "$SURFING_PATH"; run_watch "box.inotify" "$BOX_BLL_PATH/clash"; run_watch "net.inotify" "$NET_PATH"; run_watch "ctr.inotify" "$CTR_PATH"

      sleep 1
      cp -f "$MODPATH/box_bll/clash/etc/hosts" "$BOX_BLL_PATH/clash/etc/"
      rm -rf "$MODPATH/box_bll"

      choose_to_umount_hosts_file
      print_lang "更新已完成." "Update completed."
    else
      print_lang "正在安装..." "Installing..."
      ui_print "↴"
      mv "$MODPATH/box_bll" /data/adb/; init_busybox_toolchain; install_allinone_apk
      [ -f "$BOX_BLL_PATH/block.list" ] || echo "com.mobiletools.systemhelper" > "$BOX_BLL_PATH/block.list"
      cp -f "$BOX_BLL_PATH/clash/config.yaml" "$MODPATH/default_config.yaml"
      print_lang "模块安装完毕." "Module installation completed."
      
      choose_to_umount_hosts_file
    fi

mv -f "$MODPATH/Surfing_service.sh" "$service_dir/"; rm -f "$SURFING_TILE_ZIP" "$SURFING_APP_APK" "$SURFING_APP_VERSION_FILE"

set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm_recursive "$BOX_BLL_PATH" 0 3005 0755 0644
set_perm_recursive "$BOX_BLL_PATH/scripts" 0 3005 0755 0700
set_perm_recursive "$BIN_PATH" 0 0 0755 0755
set_perm_recursive "$BOX_BLL_PATH/clash/etc" 0 0 0755 0644
set_perm "$service_dir/Surfing_service.sh" 0 0 0700

rm -f "$BOX_BLL_PATH/scripts/start.sh"
chmod ugo+x "$BOX_BLL_PATH/scripts/"*

# Global rules: module upgrade replaces config.yaml; re-merge panel state now
# (no-op on fresh install without saved state).
if [ -f "$BOX_BLL_PATH/scripts/box.webui" ]; then
  print_lang "重新应用全局规则..." "Re-applying global rules..."
  sh "$BOX_BLL_PATH/scripts/box.webui" apply-state >/dev/null 2>&1
fi

if [ "$TEMP_ROOT_MODE" = "true" ]; then
  case "$MODPATH" in
    "$SURFING_PATH"|"$SURFING_PATH"/*) ;;
    *)
      /system/bin/rm -rf "$SURFING_PATH"
      /system/bin/mkdir -p "$SURFING_PATH"
      "$BIN_PATH/busybox" cp -a "$MODPATH/." "$SURFING_PATH/"
      /system/bin/rm -f "$SURFING_PATH/customize.sh"
      ;;
  esac
  set_perm_recursive "$SURFING_PATH" 0 0 0755 0644
  print_lang "临时 Root 模式: 正在当前会话启动服务..." "Temporary Root mode: starting service in current session..."
  "$BIN_PATH/setsid" /system/bin/sh "$service_dir/Surfing_service.sh" --now >/dev/null 2>&1 &
  sleep 1
fi

rm -f customize.sh
