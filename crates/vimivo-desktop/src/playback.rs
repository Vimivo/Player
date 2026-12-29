//! libmpv client API. Only the worker thread owns or calls the handle.
use libloading::Library;
use std::ffi::{c_char, c_int, c_void, CStr, CString};
use std::sync::mpsc::{self, Receiver, Sender};
use std::time::Duration;

type Handle = *mut c_void;
type OptionFn = unsafe extern "C" fn(Handle, *const c_char, *const c_char) -> c_int;
struct Engine {
    handle: Handle,
    destroy: unsafe extern "C" fn(Handle),
    command: unsafe extern "C" fn(Handle, *const *const c_char) -> c_int,
    property: unsafe extern "C" fn(Handle, *const c_char) -> *mut c_char,
    free: unsafe extern "C" fn(*mut c_void),
    _library: Library,
}

impl Drop for Engine {
    fn drop(&mut self) {
        unsafe { (self.destroy)(self.handle) }
    }
}

impl Engine {
    fn new() -> Result<Self, Box<dyn std::error::Error>> {
        let name = if cfg!(windows) {
            "libmpv-2.dll"
        } else if cfg!(target_os = "macos") {
            "libmpv.2.dylib"
        } else {
            "libmpv.so.2"
        };
        let path = std::env::current_exe()?.with_file_name(name);
        // Resolve every symbol before creating the handle. The library outlives destroy.
        unsafe {
            let lib = Library::new(path)?;
            let create = *lib.get::<unsafe extern "C" fn() -> Handle>(b"mpv_create")?;
            let init = *lib.get::<unsafe extern "C" fn(Handle) -> c_int>(b"mpv_initialize")?;
            let option = *lib.get::<OptionFn>(b"mpv_set_option_string")?;
            let engine = Self {
                destroy: *lib.get(b"mpv_terminate_destroy")?,
                command: *lib.get(b"mpv_command")?,
                property: *lib.get(b"mpv_get_property_string")?,
                free: *lib.get(b"mpv_free")?,
                handle: std::ptr::NonNull::new(create())
                    .ok_or("mpv_create failed")?
                    .as_ptr(),
                _library: lib,
            };
            for (k, v) in [
                (c"config", c"no"),
                (c"terminal", c"no"),
                (c"idle", c"yes"),
                (c"keep-open", c"yes"),
                (c"hwdec", c"auto-safe"),
                (c"volume-max", c"200"),
                (c"audio-display", c"no"),
            ] {
                if option(engine.handle, k.as_ptr(), v.as_ptr()) < 0 {
                    return Err("libmpv option failed".into());
                }
            }
            #[cfg(test)]
            if option(engine.handle, c"ao".as_ptr(), c"null".as_ptr()) < 0 {
                return Err("Headless audio unavailable".into());
            }
            if init(engine.handle) < 0 {
                return Err("libmpv initialization failed".into());
            }
            Ok(engine)
        }
    }

    fn send(&self, args: &[&str]) -> Result<(), String> {
        let args = args
            .iter()
            .map(|s| CString::new(*s))
            .collect::<Result<Vec<_>, _>>()
            .map_err(|_| "Invalid argument")?;
        let mut raw: Vec<_> = args.iter().map(|s| s.as_ptr()).collect();
        raw.push(std::ptr::null());
        if unsafe { (self.command)(self.handle, raw.as_ptr()) } < 0 {
            return Err("Player command failed".into());
        }
        Ok(())
    }

    fn get(&self, key: &CStr) -> Option<String> {
        unsafe {
            let p = (self.property)(self.handle, key.as_ptr());
            if p.is_null() {
                return None;
            }
            let value = CStr::from_ptr(p).to_string_lossy().into_owned();
            (self.free)(p.cast());
            Some(value)
        }
    }
}

pub enum Control {
    Open(String),
    Toggle,
    Pause,
    Seek(f32),
    Volume(f32),
    Speed(f64),
    Decoder(&'static str),
    Stop,
}
pub enum Update {
    Error(String),
    Time(i64, i64, bool),
    End,
}
pub struct Player {
    pub tx: Sender<Control>,
    pub rx: Receiver<Update>,
    thread: Option<std::thread::JoinHandle<()>>,
}
impl Player {
    pub fn start(wake: impl Fn() + Send + 'static) -> Self {
        let (tx, commands) = mpsc::channel();
        let (events, rx) = mpsc::channel();
        let thread = std::thread::spawn(move || {
            let publish = |update| {
                events.send(update)?;
                wake();
                Ok::<_, mpsc::SendError<Update>>(())
            };
            let engine = match Engine::new() {
                Ok(engine) => engine,
                Err(cause) => {
                    let _ = publish(Update::Error(format!(
                        "Check the packaged libmpv library beside Vimivo and restart. {cause}"
                    )));
                    return;
                }
            };
            let mut active = false;
            let mut loaded = false;
            let mut idle = 0;
            let mut seek_checks = 0u8;
            loop {
                let msg = if active {
                    let poll_ms = if seek_checks > 0 { 50 } else { 120 };
                    commands.recv_timeout(Duration::from_millis(poll_ms))
                } else {
                    commands
                        .recv()
                        .map_err(|_| mpsc::RecvTimeoutError::Disconnected)
                };
                let result = match msg {
                    Ok(Control::Open(path)) => {
                        active = true;
                        loaded = false;
                        idle = 0;
                        seek_checks = 0;
                        engine
                            .send(&["loadfile", &path, "replace"])
                            .and_then(|_| engine.send(&["set", "pause", "no"]))
                    }
                    Ok(Control::Toggle) => {
                        active = true;
                        engine.send(&["cycle", "pause"])
                    }
                    Ok(Control::Pause) => {
                        active = true;
                        engine.send(&["set", "pause", "yes"])
                    }
                    Ok(Control::Seek(n)) => {
                        // A paused player normally sleeps. Wake it until the new position settles.
                        active = true;
                        seek_checks = 15;
                        engine.send(&[
                            "seek",
                            &n.clamp(0., 100.).to_string(),
                            "absolute-percent+exact",
                        ])
                    }
                    Ok(Control::Volume(v)) => {
                        engine.send(&["set", "volume", &v.clamp(0., 200.).to_string()])
                    }
                    Ok(Control::Speed(s)) => {
                        engine.send(&["set", "speed", &s.clamp(0.25, 4.0).to_string()])
                    }
                    Ok(Control::Decoder(mode)) => engine.send(&["set", "hwdec", mode]),
                    Ok(Control::Stop) | Err(mpsc::RecvTimeoutError::Disconnected) => break,
                    Err(mpsc::RecvTimeoutError::Timeout) => Ok(()),
                };
                if let Err(error) = result {
                    let _ = publish(Update::Error(error));
                }
                if !active {
                    continue;
                }
                if engine.get(c"idle-active").as_deref() == Some("yes") {
                    idle += 1;
                    if idle >= 10 {
                        active = false;
                        let _ = publish(Update::Error(
                            "Unable to open media. Check the file and decoder.".into(),
                        ));
                    }
                    continue;
                }
                if loaded && engine.get(c"eof-reached").as_deref() == Some("yes") {
                    active = false;
                    let _ = publish(Update::End);
                    continue;
                }
                if seek_checks > 0 {
                    seek_checks -= 1;
                    if seek_checks > 0 && engine.get(c"seeking").as_deref() == Some("yes") {
                        continue;
                    }
                    seek_checks = 0;
                }
                let millis = |name| {
                    engine
                        .get(name)
                        .and_then(|v| v.parse::<f64>().ok())
                        .map(|v| (v * 1000.) as i64)
                };
                if let Some(position) = millis(c"time-pos") {
                    loaded = true;
                    let playing = engine.get(c"pause").as_deref() == Some("no");
                    if publish(Update::Time(
                        position,
                        millis(c"duration").unwrap_or(0),
                        playing,
                    ))
                    .is_err()
                    {
                        break;
                    }
                    active = playing;
                }
            }
        });
        Self {
            tx,
            rx,
            thread: Some(thread),
        }
    }
}
impl Drop for Player {
    fn drop(&mut self) {
        let _ = self.tx.send(Control::Stop);
        if let Some(thread) = self.thread.take() {
            let _ = thread.join();
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn paused_seek_reports_position_without_resuming() {
        let Some(path) = std::env::var_os("VIMIVO_NATIVE_TEST_CLIP") else {
            return;
        };
        let player = Player::start(|| {});
        let file = std::fs::canonicalize(path).unwrap();
        player
            .tx
            .send(Control::Open(file.to_str().unwrap().into()))
            .unwrap();
        let mut paused = false;
        let mut requested = false;
        for _ in 0..30 {
            match player.rx.recv_timeout(Duration::from_secs(5)).unwrap() {
                Update::Time(_, dur, true) if dur > 0 && !paused => {
                    player.tx.send(Control::Toggle).unwrap();
                    paused = true;
                }
                Update::Time(pos, dur, false) if paused && dur > 0 => {
                    if requested && (pos - dur / 2).abs() < 500 {
                        return;
                    }
                    if !requested {
                        player.tx.send(Control::Seek(50.)).unwrap();
                        requested = true;
                    }
                }
                Update::Error(message) => panic!("{message}"),
                Update::End => panic!("Unexpected EOF"),
                _ => {}
            }
        }
        panic!("Paused seek did not settle");
    }

    #[test]
    fn native_playback_advances_and_seeks() {
        let Some(path) = std::env::var_os("VIMIVO_NATIVE_TEST_CLIP") else {
            return;
        };
        let file = std::fs::canonicalize(path).unwrap();
        let player = Player::start(|| {});
        player.tx.send(Control::Volume(0.)).unwrap();
        player
            .tx
            .send(Control::Open(file.to_str().unwrap().into()))
            .unwrap();
        let mut requested = false;
        for _ in 0..60 {
            match player.rx.recv_timeout(Duration::from_secs(5)).unwrap() {
                Update::Time(pos, dur, true) if pos > 0 && dur > 0 => {
                    if requested && pos >= dur / 2 {
                        return;
                    }
                    if !requested {
                        player.tx.send(Control::Seek(50.)).unwrap();
                        requested = true;
                    }
                }
                Update::Error(message) => panic!("{message}"),
                Update::End => panic!("Unexpected EOF"),
                _ => {}
            }
        }
        panic!("No progress after seek");
    }
}
