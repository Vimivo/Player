//! Offline Wi-Fi File Sharing Engine: Embedded Web UI,
//! Range Header streaming parser, Multipart Upload parser, and Path Sanitizer.

use serde::{Deserialize, Serialize};
use std::io::{BufRead, BufReader, Read, Write};
use std::net::{TcpListener, TcpStream};
use std::path::PathBuf;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;
use std::thread;
use std::time::Duration;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SharedFileInfo {
    pub name: String,
    pub size_bytes: u64,
    pub mime_type: String,
}

pub struct WifiServerHandle {
    pub port: u16,
    running: Arc<AtomicBool>,
}

impl WifiServerHandle {
    pub fn stop(&self) {
        self.running.store(false, Ordering::SeqCst);
    }

    pub fn is_running(&self) -> bool {
        self.running.load(Ordering::SeqCst)
    }
}

pub struct WifiTransferServer;

impl WifiTransferServer {
    /// Starts embedded HTTP file transfer server on given address (e.g. "0.0.0.0:8080" or "127.0.0.1:0").
    pub fn start(
        bind_addr: &str,
        device_name: String,
        storage_dir: PathBuf,
    ) -> Result<WifiServerHandle, std::io::Error> {
        let listener = TcpListener::bind(bind_addr)?;
        listener.set_nonblocking(true)?;
        let port = listener.local_addr()?.port();
        let running = Arc::new(AtomicBool::new(true));
        let running_clone = Arc::clone(&running);

        thread::spawn(move || {
            while running_clone.load(Ordering::SeqCst) {
                match listener.accept() {
                    Ok((mut stream, _)) => {
                        // Darwin can inherit non-blocking mode from the listener. Each client uses
                        // blocking reads with a timeout so a request can arrive in several packets.
                        let timeout = Some(Duration::from_secs(5));
                        if stream.set_nonblocking(false)
                            .and_then(|_| stream.set_read_timeout(timeout))
                            .and_then(|_| stream.set_write_timeout(timeout))
                            .is_err()
                        {
                            continue;
                        }
                        Self::handle_connection(&mut stream, &device_name, &storage_dir);
                    }
                    Err(ref e) if e.kind() == std::io::ErrorKind::WouldBlock => {
                        thread::sleep(Duration::from_millis(30));
                    }
                    Err(_) => {
                        break;
                    }
                }
            }
        });

        Ok(WifiServerHandle { port, running })
    }

    fn handle_connection(stream: &mut TcpStream, device_name: &str, storage_dir: &std::path::Path) {
        let mut reader = BufReader::new(&mut *stream);
        let Some(request) = Self::read_request_headers(&mut reader) else {
            return;
        };
        let first_line = request.lines().next().unwrap_or("");
        let mut parts = first_line.split_whitespace();
        let method = parts.next().unwrap_or("");
        let path = parts.next().unwrap_or("/");

        if method == "GET" && (path == "/" || path == "/index.html") {
            let files = Self::scan_storage_dir(storage_dir);
            let body = WifiTransferEngine::render_web_ui(device_name, &files);
            let response = format!(
                "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{}",
                body.len(),
                body
            );
            let _ = stream.write_all(response.as_bytes());
        } else if method == "GET" && path.starts_with("/download/") {
            let raw_name = path.trim_start_matches("/download/");
            let decoded_name = url_decode(raw_name);
            let sanitized = WifiTransferEngine::sanitize_filename(&decoded_name);
            let file_path = storage_dir.join(&sanitized);

            if let Ok(metadata) = std::fs::metadata(&file_path) {
                let total_size = metadata.len();
                let mime = WifiTransferEngine::detect_mime_type(&sanitized);

                let range = request.lines().find_map(|line| {
                    if line.to_lowercase().starts_with("range:") {
                        let val = line.split_once(':')?.1.trim();
                        WifiTransferEngine::parse_range_header(val, total_size)
                    } else {
                        None
                    }
                });

                if let Some((start, end)) = range {
                    let content_length = end - start + 1;
                    let header = format!(
                        "HTTP/1.1 206 Partial Content\r\nContent-Type: {}\r\nContent-Range: bytes {}-{}/{}\r\nContent-Length: {}\r\nAccept-Ranges: bytes\r\nConnection: close\r\n\r\n",
                        mime, start, end, total_size, content_length
                    );
                    let _ = stream.write_all(header.as_bytes());

                    if let Ok(mut f) = std::fs::File::open(&file_path) {
                        use std::io::Seek;
                        if f.seek(std::io::SeekFrom::Start(start)).is_ok() {
                            let mut take = f.take(content_length);
                            let _ = std::io::copy(&mut take, stream);
                        }
                    }
                } else {
                    let header = format!(
                        "HTTP/1.1 200 OK\r\nContent-Type: {}\r\nContent-Length: {}\r\nAccept-Ranges: bytes\r\nConnection: close\r\n\r\n",
                        mime, total_size
                    );
                    let _ = stream.write_all(header.as_bytes());
                    if let Ok(mut f) = std::fs::File::open(&file_path) {
                        let _ = std::io::copy(&mut f, stream);
                    }
                }
            } else {
                let not_found = "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                let _ = stream.write_all(not_found.as_bytes());
            }
        } else if method == "POST" && path == "/upload" {
            const MAX_UPLOAD_BYTES: u64 = 256 * 1024 * 1024;
            let content_length = request.lines().find_map(|line| {
                let (k, v) = line.split_once(':')?;
                if k.eq_ignore_ascii_case("content-length") {
                    v.trim().parse::<u64>().ok()
                } else {
                    None
                }
            });
            let content_type = request.lines().find_map(|line| {
                let (k, v) = line.split_once(':')?;
                if k.eq_ignore_ascii_case("content-type") {
                    Some(v.trim().to_string())
                } else {
                    None
                }
            });

            let Some(len) = content_length else {
                let bad = "HTTP/1.1 411 Length Required\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                let _ = stream.write_all(bad.as_bytes());
                return;
            };
            if len == 0 || len > MAX_UPLOAD_BYTES {
                let too_large = "HTTP/1.1 413 Payload Too Large\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                let _ = stream.write_all(too_large.as_bytes());
                return;
            }

            let mut body = Vec::with_capacity(len.min(1024 * 1024) as usize);
            if reader.take(len).read_to_end(&mut body).is_err() {
                let err = "HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                let _ = stream.write_all(err.as_bytes());
                return;
            }

            let saved = match content_type.as_deref().and_then(extract_multipart_boundary) {
                Some(boundary) => Self::save_multipart_upload(&body, &boundary, storage_dir),
                None => {
                    let raw_name = request
                        .lines()
                        .find_map(|line| {
                            let (k, v) = line.split_once(':')?;
                            if k.eq_ignore_ascii_case("x-filename") {
                                Some(url_decode(v.trim()))
                            } else {
                                None
                            }
                        })
                        .unwrap_or_else(|| "uploaded_media.bin".to_string());
                    let sanitized = WifiTransferEngine::sanitize_filename(&raw_name);
                    std::fs::create_dir_all(storage_dir)
                        .and_then(|_| std::fs::write(storage_dir.join(&sanitized), &body))
                        .map(|_| sanitized)
                }
            };

            match saved {
                Ok(saved_name) => {
                    let msg = format!("Saved {}", saved_name);
                    let response = format!(
                        "HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{}",
                        msg.len(),
                        msg
                    );
                    let _ = stream.write_all(response.as_bytes());
                }
                Err(_) => {
                    let err = "HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                    let _ = stream.write_all(err.as_bytes());
                }
            }
        } else {
            let not_found = "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
            let _ = stream.write_all(not_found.as_bytes());
        }
    }

    fn save_multipart_upload(
        body: &[u8],
        boundary: &str,
        storage_dir: &std::path::Path,
    ) -> Result<String, std::io::Error> {
        let marker = format!("--{}", boundary).into_bytes();
        let start = find_subslice(body, &marker)
            .ok_or_else(|| std::io::Error::new(std::io::ErrorKind::InvalidData, "missing boundary"))?;
        let after_marker = &body[start + marker.len()..];
        let after_crlf = after_marker.strip_prefix(b"\r\n").unwrap_or(after_marker);
        let header_end = find_subslice(after_crlf, b"\r\n\r\n")
            .ok_or_else(|| std::io::Error::new(std::io::ErrorKind::InvalidData, "missing part headers"))?;
        let part_headers = String::from_utf8_lossy(&after_crlf[..header_end]);
        let payload_start = &after_crlf[header_end + 4..];

        let closing_marker = format!("\r\n--{}", boundary).into_bytes();
        let payload_end = find_subslice(payload_start, &closing_marker)
            .ok_or_else(|| std::io::Error::new(std::io::ErrorKind::InvalidData, "missing closing boundary"))?;
        let file_bytes = &payload_start[..payload_end];

        let raw_filename = part_headers
            .lines()
            .find_map(|line| {
                let lower = line.to_lowercase();
                if lower.starts_with("content-disposition:") {
                    let idx = line.find("filename=")?;
                    let rest = &line[idx + "filename=".len()..];
                    let trimmed = rest.trim();
                    if let Some(stripped) = trimmed.strip_prefix('"') {
                        stripped.split('"').next().map(|s| s.to_string())
                    } else {
                        trimmed.split(';').next().map(|s| s.trim().to_string())
                    }
                } else {
                    None
                }
            })
            .unwrap_or_else(|| "uploaded_media.bin".to_string());

        let sanitized = WifiTransferEngine::sanitize_filename(&raw_filename);
        std::fs::create_dir_all(storage_dir)?;
        std::fs::write(storage_dir.join(&sanitized), file_bytes)?;
        Ok(sanitized)
    }

    fn read_request_headers(reader: impl BufRead) -> Option<String> {
        const MAX_HEADER_BYTES: u64 = 16 * 1024;
        let mut reader = reader.take(MAX_HEADER_BYTES);
        let mut headers = String::new();
        loop {
            let line_start = headers.len();
            if reader.read_line(&mut headers).ok()? == 0 {
                return None;
            }
            if &headers[line_start..] == "\r\n" {
                return Some(headers);
            }
        }
    }

    fn scan_storage_dir(dir: &std::path::Path) -> Vec<SharedFileInfo> {
        let mut files = Vec::new();
        if let Ok(entries) = std::fs::read_dir(dir) {
            for entry in entries.flatten() {
                if let Ok(meta) = entry.metadata() {
                    if meta.is_file() {
                        let name = entry.file_name().to_string_lossy().to_string();
                        let mime = WifiTransferEngine::detect_mime_type(&name).to_string();
                        files.push(SharedFileInfo {
                            name,
                            size_bytes: meta.len(),
                            mime_type: mime,
                        });
                    }
                }
            }
        }
        files
    }
}

pub struct WifiTransferEngine;

impl WifiTransferEngine {
    /// Sanitize user-provided filename to prevent directory traversal or invalid characters.
    pub fn sanitize_filename(filename: &str) -> String {
        let name = filename.replace('\\', "/");
        let basename = name.split('/').last().unwrap_or("unnamed_media");
        let sanitized: String = basename
            .chars()
            .filter(|c| c.is_alphanumeric() || *c == '.' || *c == '-' || *c == '_' || *c == ' ')
            .collect();

        let trimmed = sanitized.trim();
        if trimmed.is_empty() || trimmed == "." || trimmed == ".." {
            "unnamed_media.mp4".to_string()
        } else {
            trimmed.to_string()
        }
    }

    /// Parses HTTP `Range: bytes=start-end` header. Returns `(start, end)` inclusive.
    pub fn parse_range_header(header_val: &str, total_size: u64) -> Option<(u64, u64)> {
        if total_size == 0 {
            return None;
        }

        let prefix = "bytes=";
        if !header_val.starts_with(prefix) {
            return None;
        }

        let range_str = &header_val[prefix.len()..];
        let parts: Vec<&str> = range_str.split('-').collect();
        if parts.len() != 2 {
            return None;
        }

        let start_str = parts[0].trim();
        let end_str = parts[1].trim();

        if start_str.is_empty() && !end_str.is_empty() {
            // Suffix range: "-500" means the last 500 bytes
            let suffix_len: u64 = end_str.parse().ok()?;
            if suffix_len == 0 {
                return None;
            }
            let start = total_size.saturating_sub(suffix_len);
            let end = total_size - 1;
            Some((start, end))
        } else if !start_str.is_empty() && end_str.is_empty() {
            // Prefix range: "500-" means from 500 to end
            let start: u64 = start_str.parse().ok()?;
            if start >= total_size {
                return None;
            }
            Some((start, total_size - 1))
        } else if !start_str.is_empty() && !end_str.is_empty() {
            // Normal range: "500-999"
            let start: u64 = start_str.parse().ok()?;
            let end: u64 = end_str.parse().ok()?;
            if start > end || start >= total_size {
                return None;
            }
            Some((start, end.min(total_size - 1)))
        } else {
            None
        }
    }

    /// Detect MIME type based on file extension.
    pub fn detect_mime_type(filename: &str) -> &'static str {
        let lower = filename.to_lowercase();
        if lower.ends_with(".mp4") || lower.ends_with(".m4v") {
            "video/mp4"
        } else if lower.ends_with(".mkv") {
            "video/x-matroska"
        } else if lower.ends_with(".mp3") {
            "audio/mpeg"
        } else if lower.ends_with(".flac") {
            "audio/flac"
        } else if lower.ends_with(".m4a") || lower.ends_with(".aac") {
            "audio/mp4"
        } else if lower.ends_with(".webm") {
            "video/webm"
        } else if lower.ends_with(".srt") {
            "text/plain; charset=utf-8"
        } else if lower.ends_with(".vtt") {
            "text/vtt; charset=utf-8"
        } else {
            "application/octet-stream"
        }
    }

    /// Generates modern, responsive single-page HTML UI for browser file upload and download.
    pub fn render_web_ui(device_name: &str, files: &[SharedFileInfo]) -> String {
        let mut file_rows = String::new();
        for file in files {
            let size_mb = file.size_bytes as f64 / (1024.0 * 1024.0);
            file_rows.push_str(&format!(
                r#"<tr class="border-b border-gray-800 hover:bg-gray-800/50">
                    <td class="py-3 px-4 font-medium text-white">{}</td>
                    <td class="py-3 px-4 text-gray-400">{:.2} MB</td>
                    <td class="py-3 px-4 text-right">
                        <a href="/download/{}" class="text-indigo-400 hover:text-indigo-300 font-semibold" download>Download</a>
                    </td>
                </tr>"#,
                html_escape(&file.name),
                size_mb,
                url_encode(&file.name)
            ));
        }

        format!(
            r#"<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Vimivo Wi-Fi Sharing - {}</title>
    <style>
        body {{ font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif; background-color: #0f172a; color: #f8fafc; margin: 0; padding: 2rem; }}
        .container {{ max-width: 800px; margin: 0 auto; }}
        .header {{ display: flex; align-items: center; justify-content: space-between; margin-bottom: 2rem; border-b: 1px solid #334155; padding-bottom: 1rem; }}
        .dropzone {{ border: 2px dashed #6366f1; border-radius: 12px; padding: 3rem 2rem; text-align: center; background: #1e293b; cursor: pointer; margin-bottom: 2rem; transition: background 0.2s; }}
        .dropzone:hover {{ background: #334155; }}
        .btn {{ background-color: #6366f1; color: white; padding: 0.6rem 1.2rem; border-radius: 8px; border: none; font-weight: bold; cursor: pointer; text-decoration: none; display: inline-block; }}
        table {{ width: 100%; border-collapse: collapse; background: #1e293b; border-radius: 8px; overflow: hidden; }}
        th, td {{ padding: 12px 16px; text-align: left; }}
        th {{ background: #0f172a; color: #94a3b8; font-size: 0.85rem; text-transform: uppercase; }}
        tr:not(:last-child) {{ border-bottom: 1px solid #334155; }}
    </style>
</head>
<body>
    <div class="container">
        <div class="header">
            <div>
                <h1 style="margin:0; font-size:1.5rem;">Vimivo Wi-Fi Sharing</h1>
                <p style="margin:0.25rem 0 0 0; color:#94a3b8;">Connected to: {}</p>
            </div>
            <span style="background:#10b981; color:#064e3b; padding:4px 10px; border-radius:999px; font-size:0.8rem; font-weight:bold;">Online</span>
        </div>
        <div class="dropzone" id="dropzone" onclick="document.getElementById('fileInput').click()">
            <input type="file" id="fileInput" style="display:none;" multiple onchange="uploadFiles(this.files)" />
            <h3 style="margin:0 0 0.5rem 0;">Drag & Drop Media Files Here</h3>
            <p style="margin:0; color:#94a3b8; font-size:0.9rem;">or click to browse from this device (Videos, Music, Subtitles)</p>
            <div id="progress" style="margin-top:1rem; font-weight:bold; color:#a5b4fc;"></div>
        </div>
        <h2 style="font-size:1.2rem; margin-bottom:1rem;">Device Media ({})</h2>
        <table>
            <thead><tr><th>Name</th><th>Size</th><th style="text-align:right;">Action</th></tr></thead>
            <tbody>{}</tbody>
        </table>
    </div>
    <script>
        function uploadFiles(files) {{
            if (!files || files.length === 0) return;
            const progress = document.getElementById('progress');
            let uploaded = 0;
            for (let i = 0; i < files.length; i++) {{
                const formData = new FormData();
                formData.append('file', files[i]);
                progress.innerText = `Uploading ${{files[i].name}}...`;
                fetch('/upload', {{ method: 'POST', body: formData }})
                    .then(res => {{
                        uploaded++;
                        if (uploaded === files.length) {{
                            progress.innerText = 'Upload complete! Reloading...';
                            setTimeout(() => location.reload(), 1000);
                        }}
                    }})
                    .catch(err => {{ progress.innerText = 'Upload failed: ' + err; }});
            }}
        }}
    </script>
</body>
</html>"#,
            html_escape(device_name),
            html_escape(device_name),
            files.len(),
            file_rows
        )
    }
}

fn html_escape(s: &str) -> String {
    s.replace('&', "&amp;")
        .replace('<', "&lt;")
        .replace('>', "&gt;")
        .replace('"', "&quot;")
        .replace('\'', "&#39;")
}

fn url_encode(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    for byte in s.as_bytes() {
        match byte {
            b'a'..=b'z' | b'A'..=b'Z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(*byte as char);
            }
            _ => out.push_str(&format!("%{:02X}", byte)),
        }
    }
    out
}

fn url_decode(s: &str) -> String {
    let bytes = s.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%' && i + 2 < bytes.len() {
            if let Ok(hex) = std::str::from_utf8(&bytes[i + 1..i + 3]) {
                if let Ok(val) = u8::from_str_radix(hex, 16) {
                    out.push(val);
                    i += 3;
                    continue;
                }
            }
        } else if bytes[i] == b'+' {
            out.push(b' ');
            i += 1;
            continue;
        }
        out.push(bytes[i]);
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

fn extract_multipart_boundary(content_type: &str) -> Option<String> {
    if !content_type.to_lowercase().contains("multipart/form-data") {
        return None;
    }
    for part in content_type.split(';').skip(1) {
        let trimmed = part.trim();
        if let Some(rest) = trimmed.strip_prefix("boundary=").or_else(|| trimmed.strip_prefix("BOUNDARY=")) {
            let boundary = rest.trim_matches('"').trim();
            if !boundary.is_empty() {
                return Some(boundary.to_string());
            }
        }
    }
    None
}

fn find_subslice(haystack: &[u8], needle: &[u8]) -> Option<usize> {
    if needle.is_empty() {
        return Some(0);
    }
    haystack.windows(needle.len()).position(|w| w == needle)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_filename_sanitization() {
        assert_eq!(
            WifiTransferEngine::sanitize_filename("../../etc/passwd"),
            "passwd"
        );
        assert_eq!(
            WifiTransferEngine::sanitize_filename("C:\\Movies\\Inception (2010).mkv"),
            "Inception 2010.mkv"
        );
        assert_eq!(
            WifiTransferEngine::sanitize_filename("  "),
            "unnamed_media.mp4"
        );
    }

    #[test]
    fn test_parse_range_header() {
        let total = 10000;
        // bytes=0-499
        assert_eq!(
            WifiTransferEngine::parse_range_header("bytes=0-499", total),
            Some((0, 499))
        );
        // bytes=5000-
        assert_eq!(
            WifiTransferEngine::parse_range_header("bytes=5000-", total),
            Some((5000, 9999))
        );
        // bytes=-1000 (last 1000 bytes)
        assert_eq!(
            WifiTransferEngine::parse_range_header("bytes=-1000", total),
            Some((9000, 9999))
        );
        assert_eq!(WifiTransferEngine::parse_range_header("bytes=-0", total), None);
        // invalid
        assert_eq!(
            WifiTransferEngine::parse_range_header("bytes=15000-", total),
            None
        );
    }

    #[test]
    fn test_detect_mime_type() {
        assert_eq!(WifiTransferEngine::detect_mime_type("movie.mp4"), "video/mp4");
        assert_eq!(WifiTransferEngine::detect_mime_type("song.flac"), "audio/flac");
        assert_eq!(WifiTransferEngine::detect_mime_type("sub.srt"), "text/plain; charset=utf-8");
    }

    #[test]
    fn test_render_web_ui() {
        let files = vec![SharedFileInfo {
            name: "sample.mp4".to_string(),
            size_bytes: 10 * 1024 * 1024,
            mime_type: "video/mp4".to_string(),
        }];
        let html = WifiTransferEngine::render_web_ui("Pixel 8 Pro", &files);
        assert!(html.contains("Pixel 8 Pro"));
        assert!(html.contains("sample.mp4"));
        assert!(html.contains("10.00 MB"));
    }

    #[test]
    fn reads_headers_in_small_chunks_and_rejects_incomplete_headers() {
        let request = b"GET / HTTP/1.1\r\nHost: localhost\r\n\r\n";
        let reader = BufReader::with_capacity(2, request.as_slice());
        assert_eq!(
            WifiTransferServer::read_request_headers(reader).as_deref(),
            std::str::from_utf8(request).ok()
        );
        assert_eq!(
            WifiTransferServer::read_request_headers(&request[..request.len() - 2]),
            None
        );
    }

    #[test]
    fn test_wifi_server_http_lifecycle() {
        let temp_dir = tempfile::tempdir().unwrap();
        let server = WifiTransferServer::start("127.0.0.1:0", "TestDevice".into(), temp_dir.path().to_path_buf())
            .expect("Server binds successfully");
        assert!(server.is_running());
        assert!(server.port > 0);

        // Connect and send HTTP GET
        let mut client = TcpStream::connect(("127.0.0.1", server.port)).expect("Client connects");
        client.write_all(b"GET / HTTP/1.1\r\n").unwrap();
        thread::sleep(Duration::from_millis(90));
        client.write_all(b"Host: localhost\r\n\r\n").unwrap();

        let mut response = Vec::new();
        client.set_read_timeout(Some(Duration::from_secs(5))).unwrap();
        client.read_to_end(&mut response).expect("Read the full HTTP response");
        let resp_str = String::from_utf8_lossy(&response);
        assert!(resp_str.starts_with("HTTP/1.1 200 OK"), "HTTP response: {resp_str:?}");
        assert!(resp_str.contains("Vimivo Wi-Fi Sharing"));

        server.stop();
        assert!(!server.is_running());
    }

    #[test]
    fn test_wifi_server_multipart_upload_and_url_decoded_download() {
        let temp_dir = tempfile::tempdir().unwrap();
        let server = WifiTransferServer::start("127.0.0.1:0", "TestDevice".into(), temp_dir.path().to_path_buf())
            .expect("Server binds successfully");

        let boundary = "----VimivoBoundary123";
        let payload = b"HELLO_VIMIVO_AUDIO_BYTES";
        let mut body = Vec::new();
        body.extend_from_slice(format!("--{}\r\n", boundary).as_bytes());
        body.extend_from_slice(b"Content-Disposition: form-data; name=\"file\"; filename=\"My Song 01.mp3\"\r\n");
        body.extend_from_slice(b"Content-Type: audio/mpeg\r\n\r\n");
        body.extend_from_slice(payload);
        body.extend_from_slice(format!("\r\n--{}--\r\n", boundary).as_bytes());

        let mut client = TcpStream::connect(("127.0.0.1", server.port)).unwrap();
        let req = format!(
            "POST /upload HTTP/1.1\r\nHost: localhost\r\nContent-Type: multipart/form-data; boundary={}\r\nContent-Length: {}\r\n\r\n",
            boundary,
            body.len()
        );
        client.write_all(req.as_bytes()).unwrap();
        client.write_all(&body).unwrap();
        let mut upload_resp = Vec::new();
        client.read_to_end(&mut upload_resp).unwrap();
        assert!(String::from_utf8_lossy(&upload_resp).starts_with("HTTP/1.1 200 OK"));
        assert_eq!(std::fs::read(temp_dir.path().join("My Song 01.mp3")).unwrap(), payload);

        // Download with URL-encoded spaces
        let mut dl = TcpStream::connect(("127.0.0.1", server.port)).unwrap();
        dl.write_all(b"GET /download/My%20Song%2001.mp3 HTTP/1.1\r\nHost: localhost\r\n\r\n").unwrap();
        let mut dl_resp = Vec::new();
        dl.read_to_end(&mut dl_resp).unwrap();
        let dl_str = String::from_utf8_lossy(&dl_resp);
        assert!(dl_str.starts_with("HTTP/1.1 200 OK"));
        assert!(dl_str.ends_with("HELLO_VIMIVO_AUDIO_BYTES"));

        server.stop();
    }
}