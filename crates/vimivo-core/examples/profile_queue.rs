use std::{hint::black_box, time::Instant};
use vimivo_core::queue::PlayQueue;

fn main() {
    const QUEUE_SIZE: usize = 100_000;
    const CYCLES: usize = 50;

    let ids = (0..QUEUE_SIZE).map(|index| format!("media-{index:038}")).collect();
    let mut queue = PlayQueue::new();
    queue.replace(ids, QUEUE_SIZE / 2);

    let start = Instant::now();
    for _ in 0..CYCLES {
        queue.set_shuffled(true);
        black_box(queue.ids());
        queue.set_shuffled(false);
        black_box(queue.ids());
    }
    println!("{CYCLES} shuffle round trips of {QUEUE_SIZE} entries: {:.3} s", start.elapsed().as_secs_f64());
}
