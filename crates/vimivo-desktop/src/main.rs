//! Vimivo Desktop: Pure Rust Native Media Player for Windows and Linux using Slint.

mod playback;
use playback::{Control, Player, Update};
use std::rc::Rc;
use std::sync::Mutex;
use std::time::{SystemTime, UNIX_EPOCH};
use vimivo_core::ab_loop::AbLoop;
use vimivo_core::audio::{BassBoost, StereoVirtualizer, VoiceClarity};
use vimivo_core::db::VimivoDatabase;
use vimivo_core::model::{LibraryQuery, QueueRepeatMode};
use vimivo_core::queue::PlayQueue;
use vimivo_core::vault::{VaultConfig, VaultManager};
use vimivo_core::wifi_transfer::{WifiServerHandle, WifiTransferServer};

slint::include_modules!();

fn format_duration(millis: Option<i64>) -> String {
    match millis {
        Some(ms) => {
            let total_sec = ms.max(0) / 1000;
            let m = total_sec / 60;
            let s = total_sec % 60;
            if m >= 60 {
                format!("{}:{:02}:{:02}", m / 60, m % 60, s)
            } else {
                format!("{:02}:{:02}", m, s)
            }
        }
        None => "--:--".to_string(),
    }
}

fn current_epoch_seconds() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_secs()
}

fn get_database_dir() -> Option<std::path::PathBuf> {
    #[cfg(target_os = "windows")]
    {
        if let Ok(appdata) = std::env::var("APPDATA") {
            let mut path = std::path::PathBuf::from(appdata);
            path.push("vimivo");
            return Some(path);
        }
    }

    #[cfg(target_os = "macos")]
    {
        if let Ok(home) = std::env::var("HOME") {
            let mut path = std::path::PathBuf::from(home);
            path.push("Library");
            path.push("Application Support");
            path.push("vimivo");
            return Some(path);
        }
    }

    #[cfg(not(any(target_os = "windows", target_os = "macos")))]
    {
        if let Ok(xdg) = std::env::var("XDG_DATA_HOME") {
            let mut path = std::path::PathBuf::from(xdg);
            path.push("vimivo");
            return Some(path);
        } else if let Ok(home) = std::env::var("HOME") {
            let mut path = std::path::PathBuf::from(home);
            path.push(".local");
            path.push("share");
            path.push("vimivo");
            return Some(path);
        }
    }

    None
}

fn main() -> Result<(), slint::PlatformError> {
    let main_window = AppWindow::new()?;

    // 1. Initialize Vimivo Core Database (experimental Rust prototype; never seeds fake tracks)
    let db = {
        let opened_db = if let Some(dir) = get_database_dir() {
            let _ = std::fs::create_dir_all(&dir);
            let db_path = dir.join("vimivo.db");
            VimivoDatabase::open(db_path.to_str().unwrap_or("vimivo.db"))
                .or_else(|_| VimivoDatabase::open_in_memory())
        } else {
            VimivoDatabase::open_in_memory()
        };

        match opened_db {
            Ok(database) => database,
            Err(e) => panic!("Failed to initialize database: {}", e),
        }
    };

    let mut launch = None;
    for path in std::env::args_os().skip(1) {
        let Ok(file) = std::fs::canonicalize(path) else {
            continue;
        };
        if !file.is_file() {
            continue;
        }
        let Some(path) = file.to_str() else { continue };
        let kind = match file
            .extension()
            .and_then(|s| s.to_str())
            .unwrap_or("")
            .to_lowercase()
            .as_str()
        {
            "mp3" | "flac" | "ogg" | "wav" | "m4a" | "opus" => vimivo_core::model::MediaKind::Audio,
            "mp4" | "mkv" | "webm" | "mov" | "avi" | "m4v" => vimivo_core::model::MediaKind::Video,
            _ => continue,
        };
        let title = file.file_stem().unwrap_or_default().to_string_lossy();
        let item =
            vimivo_core::model::MediaItem::new(path, path.to_owned(), title.into_owned(), kind);
        if db.get_media_item(path).ok().flatten().is_some() || db.upsert_media_item(&item).is_ok() {
            launch.get_or_insert(path.to_owned());
        }
    }
    let db_ref = Rc::new(Mutex::new(db));
    let queue_ref = Rc::new(Mutex::new(PlayQueue::new()));

    // 2. Initialize Core Subsystems
    let bass_boost_ref = Rc::new(Mutex::new(BassBoost::new(44100, 2)));
    let virtualizer_ref = Rc::new(Mutex::new(StereoVirtualizer::new(1.0)));
    let voice_clarity_ref = Rc::new(Mutex::new(VoiceClarity::new(44100, 2)));

    // Vault starts uninitialized; user sets a PIN on first open instead of a hardcoded PIN.
    let vault_manager = Rc::new(Mutex::new(VaultManager::new(VaultConfig::default())));

    let wifi_server_ref: Rc<Mutex<Option<WifiServerHandle>>> = Rc::new(Mutex::new(None));

    let window = main_window.as_weak();
    let player = Rc::new(Player::start(move || {
        let _ = window.upgrade_in_event_loop(|w| w.invoke_refresh_player());
    }));
    let position = Rc::new(std::cell::Cell::new(0_i64));
    let opened = Rc::new(std::cell::Cell::new(false));
    let ab_loop_ref = Rc::new(Mutex::new(AbLoop::new()));

    // 3. Populate media list in UI
    let populate_list = {
        let db_ref = Rc::clone(&db_ref);
        let queue_ref = Rc::clone(&queue_ref);
        let window_weak = main_window.as_weak();

        move |search: &str| {
            if let Some(window) = window_weak.upgrade() {
                let db = db_ref.lock().unwrap();
                let mut q = LibraryQuery::default();
                q.text = search.to_string();

                if let Ok(page) = db.query_media_items(&q) {
                    let mut queue = queue_ref.lock().unwrap();
                    let ids: Vec<String> =
                        page.items.iter().map(|item| item.id.0.clone()).collect();
                    if search.is_empty() && queue.ids().is_empty() {
                        queue.replace(ids, 0);
                    }

                    let slint_rows: Vec<MediaRow> = page
                        .items
                        .into_iter()
                        .map(|item| MediaRow {
                            id: item.id.0.into(),
                            title: item.title.into(),
                            artist: item
                                .artist
                                .unwrap_or_else(|| "Unknown Artist".into())
                                .into(),
                            album: item.album.unwrap_or_else(|| "Unknown Album".into()).into(),
                            duration: format_duration(item.duration_millis).into(),
                        })
                        .collect();

                    let model = std::rc::Rc::new(slint::VecModel::from(slint_rows));
                    window.set_media_list(model.into());
                }
            }
        }
    };

    populate_list("");

    let seek_timer = Rc::new(slint::Timer::default());
    let length = Rc::new(std::cell::Cell::new(0_i64));
    let load = {
        let timer = seek_timer.clone();
        let duration = length.clone();
        let weak = main_window.as_weak();
        let db = db_ref.clone();
        let tx = player.tx.clone();
        let ab = ab_loop_ref.clone();
        let opened = opened.clone();
        let position = position.clone();
        Rc::new(move |id: String| {
            let Some(window) = weak.upgrade() else { return };
            if let Ok(Some(item)) = db.lock().unwrap().get_media_item(&id) {
                if tx.send(Control::Open(item.uri)).is_err() {
                    window.set_notice(
                        "Player unavailable. Check the packaged libmpv library.".into(),
                    );
                    return;
                }
                *ab.lock().unwrap() = AbLoop::new();
                window.set_ab_loop_active(false);
                window.set_ab_loop_label("A-B Loop".into());
                position.set(0);
                timer.stop();
                duration.set(0);
                window.set_seek_enabled(false);
                window.set_current_time("00:00".into());
                window.set_total_time("--:--".into());
                window.set_progress(0.);
                window.set_now_playing_title(item.title.into());
                window.set_now_playing_artist(item.artist.unwrap_or_default().into());
                opened.set(true);
            }
        })
    };
    {
        let q = queue_ref.clone();
        let tx = player.tx.clone();
        let load = load.clone();
        let opened = opened.clone();
        main_window.on_play_pause_clicked(move || {
            if opened.get() {
                let _ = tx.send(Control::Toggle);
            } else if let Some(id) = q.lock().unwrap().current_id() {
                load(id.to_owned());
            }
        });
    }
    {
        let q = queue_ref.clone();
        let load = load.clone();
        main_window.on_item_selected(move |id| {
            let mut q = q.lock().unwrap();
            if !q.jump_to_id(&id) {
                q.replace(vec![id.to_string()], 0);
            }
            load(id.to_string());
        });
    }
    {
        let q = queue_ref.clone();
        let load = load.clone();
        main_window.on_next_clicked(move || {
            if let Some(id) = q.lock().unwrap().next() {
                load(id.to_owned());
            }
        });
    }
    {
        let q = queue_ref.clone();
        let load = load.clone();
        main_window.on_previous_clicked(move || {
            if let Some(id) = q.lock().unwrap().previous() {
                load(id.to_owned());
            }
        });
    }
    {
        let tx = player.tx.clone();
        let timer = seek_timer.clone();
        let duration = length.clone();
        let weak = main_window.as_weak();
        main_window.on_progress_seeked(move |percent| {
            if let Some(w) = weak.upgrade() {
                let target = (duration.get() as f64 * percent as f64 / 100.).round() as i64;
                w.set_current_time(format_duration(Some(target)).into());
            }
            // Accessibility actions can change the value without a release.
            let sender = tx.clone();
            timer.start(
                slint::TimerMode::SingleShot,
                std::time::Duration::from_millis(220),
                move || {
                    let _ = sender.send(Control::Seek(percent));
                },
            );
        });
        let timer = seek_timer.clone();
        let sender = player.tx.clone();
        main_window.on_progress_released(move |percent| {
            if timer.running() {
                timer.stop();
                let _ = sender.send(Control::Seek(percent));
            }
        });
    }
    if let Some(id) = launch {
        main_window.invoke_item_selected(id.into());
    }

    {
        let window_weak = main_window.as_weak();
        let queue_ref = Rc::clone(&queue_ref);

        main_window.on_shuffle_toggled(move || {
            if let Some(window) = window_weak.upgrade() {
                let mut queue = queue_ref.lock().unwrap();
                let new_shuffle = !queue.is_shuffled();
                queue.set_shuffled(new_shuffle);
                window.set_is_shuffled(new_shuffle);
            }
        });
    }

    {
        let window_weak = main_window.as_weak();
        let queue_ref = Rc::clone(&queue_ref);

        main_window.on_repeat_toggled(move || {
            if let Some(window) = window_weak.upgrade() {
                let mut queue = queue_ref.lock().unwrap();
                let next_mode = match queue.repeat_mode() {
                    QueueRepeatMode::Off => QueueRepeatMode::All,
                    QueueRepeatMode::All => QueueRepeatMode::One,
                    QueueRepeatMode::One => QueueRepeatMode::Off,
                };
                queue.set_repeat_mode(next_mode);
                let mode_int = match next_mode {
                    QueueRepeatMode::Off => 0,
                    QueueRepeatMode::All => 1,
                    QueueRepeatMode::One => 2,
                };
                window.set_repeat_mode(mode_int);
            }
        });
    }

    {
        let populate = populate_list;
        main_window.on_search_changed(move |text| {
            populate(text.as_str());
        });
    }

    // DSP Callbacks
    {
        let window_weak = main_window.as_weak();
        main_window.on_toggle_dsp_panel(move || {
            if let Some(window) = window_weak.upgrade() {
                let current = window.get_show_dsp_panel();
                window.set_show_dsp_panel(!current);
            }
        });
    }

    {
        let bass_ref = Rc::clone(&bass_boost_ref);
        main_window.on_bass_boost_changed(move |val| {
            let mut bb = bass_ref.lock().unwrap();
            bb.set_gain_db(val);
        });
    }

    {
        let virt_ref = Rc::clone(&virtualizer_ref);
        main_window.on_virtualizer_changed(move |val| {
            let mut sv = virt_ref.lock().unwrap();
            sv.set_width(val);
        });
    }

    {
        let window_weak = main_window.as_weak();
        let clarity_ref = Rc::clone(&voice_clarity_ref);
        main_window.on_voice_clarity_toggled(move || {
            if let Some(window) = window_weak.upgrade() {
                let mut vc = clarity_ref.lock().unwrap();
                let new_state = !vc.is_enabled();
                vc.set_enabled(new_state);
                window.set_voice_clarity_enabled(new_state);
            }
        });
    }

    // Vault Callbacks
    {
        let window_weak = main_window.as_weak();
        let vault_ref = Rc::clone(&vault_manager);
        main_window.on_open_vault_dialog(move || {
            if let Some(window) = window_weak.upgrade() {
                let initialized = vault_ref
                    .lock()
                    .unwrap_or_else(|e| e.into_inner())
                    .is_initialized();
                window.set_show_vault_dialog(true);
                window.set_vault_pin_input("".into());
                let prompt = if initialized {
                    "Enter 4-digit PIN to access Private Vault"
                } else {
                    "Create a new 4+ digit PIN to initialize Private Vault"
                };
                window.set_vault_status_msg(prompt.into());
            }
        });
    }

    {
        let window_weak = main_window.as_weak();
        main_window.on_close_vault_dialog(move || {
            if let Some(window) = window_weak.upgrade() {
                window.set_show_vault_dialog(false);
            }
        });
    }

    {
        let window_weak = main_window.as_weak();
        let vault_ref = Rc::clone(&vault_manager);
        main_window.on_submit_vault_pin(move |pin| {
            if let Some(window) = window_weak.upgrade() {
                let mut vm = vault_ref.lock().unwrap_or_else(|e| e.into_inner());
                let now = current_epoch_seconds();
                if !vm.is_initialized() {
                    match vm.setup_pin(&pin) {
                        Ok(()) => {
                            window.set_vault_unlocked(true);
                            window.set_show_vault_dialog(false);
                            window.set_vault_status_msg("Vault PIN created and unlocked.".into());
                        }
                        Err(e) => {
                            window.set_vault_status_msg(e.to_string().into());
                        }
                    }
                } else {
                    match vm.unlock(&pin, now) {
                        Ok(_token) => {
                            window.set_vault_unlocked(true);
                            window.set_show_vault_dialog(false);
                            window.set_vault_status_msg("Vault unlocked successfully!".into());
                        }
                        Err(e) => {
                            window.set_vault_status_msg(e.to_string().into());
                        }
                    }
                }
            }
        });
    }

    // Wi-Fi Transfer Server Callback — NEVER expose the database directory!
    {
        let window_weak = main_window.as_weak();
        let wifi_ref = Rc::clone(&wifi_server_ref);
        main_window.on_toggle_wifi_server(move || {
            if let Some(window) = window_weak.upgrade() {
                let mut handle_opt = wifi_ref.lock().unwrap_or_else(|e| e.into_inner());
                if let Some(handle) = handle_opt.take() {
                    handle.stop();
                    window.set_wifi_server_active(false);
                    window.set_wifi_server_url("".into());
                } else {
                    let transfer_dir = get_database_dir()
                        .map(|d| d.join("wifi_transfers"))
                        .unwrap_or_else(|| std::env::temp_dir().join("vimivo_wifi_transfers"));
                    let _ = std::fs::create_dir_all(&transfer_dir);
                    // Bind to loopback by default in prototype mode until LAN pairing token UI exists
                    if let Ok(server) = WifiTransferServer::start(
                        "127.0.0.1:0",
                        "Vimivo Desktop".into(),
                        transfer_dir,
                    ) {
                        let url = format!("http://127.0.0.1:{}", server.port);
                        window.set_wifi_server_active(true);
                        window.set_wifi_server_url(url.into());
                        *handle_opt = Some(server);
                    }
                }
            }
        });
    }

    {
        let tx = player.tx.clone();
        main_window.on_volume_changed(move |v| {
            let _ = tx.send(Control::Volume(v));
        });
    }
    {
        let weak = main_window.as_weak();
        let tx = player.tx.clone();
        main_window.on_decoder_mode_toggled(move || {
            if let Some(w) = weak.upgrade() {
                let (label, mode) = if w.get_decoder_mode() == "Auto" {
                    ("Software", "no")
                } else {
                    ("Auto", "auto-safe")
                };
                if tx.send(Control::Decoder(mode)).is_ok() {
                    w.set_decoder_mode(label.into());
                }
            }
        });
    }
    {
        let weak = main_window.as_weak();
        let ab = ab_loop_ref.clone();
        let position = position.clone();
        main_window.on_ab_loop_clicked(move || {
            if let Some(w) = weak.upgrade() {
                let mut ab = ab.lock().unwrap();
                ab.step(position.get());
                w.set_ab_loop_label(ab.button_label().into());
                w.set_ab_loop_active(ab.is_active());
            }
        });
    }
    {
        let weak = main_window.as_weak();
        main_window.on_toggle_stats_dialog(move || {
            if let Some(w) = weak.upgrade() {
                w.set_show_stats_dialog(!w.get_show_stats_dialog());
            }
        });
    }
    {
        let weak = main_window.as_weak();
        main_window.on_refresh_player(move || {
            let Some(w) = weak.upgrade() else { return };
            while let Ok(event) = player.rx.try_recv() {
                match event {
                    Update::Error(error) => {
                        seek_timer.stop();
                        w.set_seek_enabled(false);
                        w.set_notice(error.into());
                        w.set_is_playing(false);
                        opened.set(false);
                    }
                    Update::End => {
                        seek_timer.stop();
                        w.set_seek_enabled(false);
                        w.set_is_playing(false);
                        opened.set(false);
                        if let Some(id) = queue_ref.lock().unwrap().next() {
                            load(id.to_owned());
                        }
                    }
                    Update::Time(pos, duration, playing) => {
                        position.set(pos);
                        w.set_notice("".into());
                        w.set_is_playing(playing);
                        length.set(duration);
                        w.set_seek_enabled(duration > 0);
                        if seek_timer.running() {
                            continue;
                        }
                        w.set_current_time(format_duration(Some(pos)).into());
                        w.set_total_time(format_duration(Some(duration)).into());
                        if duration > 0 {
                            w.set_progress(100. * pos as f32 / duration as f32);
                            if let Some(start) = ab_loop_ref.lock().unwrap().check_loop(pos) {
                                let _ = player
                                    .tx
                                    .send(Control::Seek(100. * start as f32 / duration as f32));
                            }
                        }
                    }
                }
            }
        });
    }
    println!("Starting Vimivo Desktop Player (Rust + Slint)...");
    main_window.run()
}

#[cfg(test)]
mod time_tests {
    #[test]
    fn player_clock_boundaries() {
        for (input, expected) in [
            (None, "--:--"),
            (Some(-1), "00:00"),
            (Some(3599999), "59:59"),
            (Some(3600000), "1:00:00"),
        ] {
            assert_eq!(super::format_duration(input), expected);
        }
    }
}
