#include <vlc/vlc.h>

// Use the local VLC 3 SDK. Never let the engine load a user's VLC configuration or fetch artwork.
static inline libvlc_instance_t *vimivo_vlc_create(void) {
    const char *args[] = {"--ignore-config", "--no-metadata-network-access", "--no-video-title-show",
                          "--no-media-library", "--no-osd", "--no-snapshot-preview"};
    return libvlc_new(sizeof(args) / sizeof(args[0]), args);
}
