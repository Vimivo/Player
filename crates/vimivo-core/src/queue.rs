//! Pure Logic Playback Queue.

use crate::model::QueueRepeatMode;
use rand::{thread_rng, Rng};

#[derive(Debug, Clone)]
pub struct PlayQueue {
    items: Vec<String>,
    // Each rank moves with its occurrence, even when media IDs repeat.
    original_ranks: Option<Vec<usize>>,
    current_index: usize,
    shuffled: bool,
    repeat: QueueRepeatMode,
}

impl Default for PlayQueue {
    fn default() -> Self {
        Self::new()
    }
}

impl PlayQueue {
    pub fn new() -> Self {
        Self {
            items: Vec::new(),
            original_ranks: None,
            current_index: 0,
            shuffled: false,
            repeat: QueueRepeatMode::Off,
        }
    }

    pub fn ids(&self) -> &[String] {
        &self.items
    }

    pub fn size(&self) -> usize {
        self.items.len()
    }

    pub fn is_empty(&self) -> bool {
        self.items.is_empty()
    }

    pub fn current_index(&self) -> usize {
        self.current_index
    }

    pub fn current_id(&self) -> Option<&str> {
        self.items.get(self.current_index).map(|s| s.as_str())
    }

    pub fn is_shuffled(&self) -> bool {
        self.shuffled
    }

    pub fn repeat_mode(&self) -> QueueRepeatMode {
        self.repeat
    }

    pub fn set_repeat_mode(&mut self, mode: QueueRepeatMode) {
        self.repeat = mode;
    }

    pub fn replace(&mut self, ids: Vec<String>, start_index: usize) {
        self.items = ids;
        self.original_ranks = None;
        if self.items.is_empty() {
            self.current_index = 0;
        } else {
            self.current_index = start_index.min(self.items.len() - 1);
        }
        if self.shuffled {
            self.shuffle_behind_current();
        }
    }

    pub fn jump_to(&mut self, index: usize) -> bool {
        if index < self.items.len() {
            self.current_index = index;
            true
        } else {
            false
        }
    }

    pub fn jump_to_id(&mut self, id: &str) -> bool {
        if let Some(pos) = self.items.iter().position(|x| x == id) {
            self.current_index = pos;
            true
        } else {
            false
        }
    }

    pub fn append(&mut self, id: String) {
        self.insert(self.items.len(), id);
    }

    pub fn insert_next(&mut self, id: String) {
        let insert_at = if self.items.is_empty() {
            0
        } else {
            (self.current_index + 1).min(self.items.len())
        };
        self.insert(insert_at, id);
    }

    fn insert(&mut self, index: usize, id: String) {
        self.items.insert(index, id);
        if let Some(ranks) = &mut self.original_ranks {
            ranks.insert(index, ranks.len());
        }
    }

    pub fn remove(&mut self, index: usize) -> bool {
        if index >= self.items.len() {
            return false;
        }
        self.items.remove(index);
        if let Some(ranks) = &mut self.original_ranks {
            let removed_rank = ranks.remove(index);
            // Keep ranks a dense permutation so restoring order can swap entries in place.
            for rank in ranks {
                *rank -= usize::from(*rank > removed_rank);
            }
        }
        let was_current = index == self.current_index;
        if index < self.current_index {
            self.current_index = self.current_index.saturating_sub(1);
        } else if self.current_index >= self.items.len() {
            self.current_index = self.items.len().saturating_sub(1);
        }
        was_current
    }

    pub fn move_item(&mut self, from: usize, to: usize) {
        if from >= self.items.len() || to >= self.items.len() || from == to {
            return;
        }
        let item = self.items.remove(from);
        self.items.insert(to, item);
        if let Some(ranks) = &mut self.original_ranks {
            let rank = ranks.remove(from);
            ranks.insert(to, rank);
        }
        self.current_index = match self.current_index {
            index if index == from => to,
            index if from < index && index <= to => index - 1,
            index if to <= index && index < from => index + 1,
            index => index,
        };
    }

    pub fn set_shuffled(&mut self, shuffled: bool) {
        if self.shuffled == shuffled {
            return;
        }
        self.shuffled = shuffled;
        if shuffled {
            self.shuffle_behind_current();
        } else if let Some(mut ranks) = self.original_ranks.take() {
            self.current_index = ranks.get(self.current_index).copied().unwrap_or(0);
            for index in 0..ranks.len() {
                while ranks[index] != index {
                    let target = ranks[index];
                    self.items.swap(index, target);
                    ranks.swap(index, target);
                }
            }
        }
    }

    fn shuffle_behind_current(&mut self) {
        let len = self.items.len();
        let mut ranks: Vec<_> = (0..len).collect();
        if len > 1 {
            self.items.swap(0, self.current_index);
            ranks.swap(0, self.current_index);
            let mut rng = thread_rng();
            for index in (2..len).rev() {
                let other = rng.gen_range(1..=index);
                self.items.swap(index, other);
                ranks.swap(index, other);
            }
        }
        self.original_ranks = Some(ranks);
        self.current_index = 0;
    }

    /// Determines the next item ID to play based on current index and repeat mode.
    pub fn next(&mut self) -> Option<&str> {
        if self.items.is_empty() {
            return None;
        }

        match self.repeat {
            QueueRepeatMode::One => self.current_id(),
            QueueRepeatMode::All => {
                self.current_index = (self.current_index + 1) % self.items.len();
                self.current_id()
            }
            QueueRepeatMode::Off => {
                if self.current_index + 1 < self.items.len() {
                    self.current_index += 1;
                    self.current_id()
                } else {
                    None
                }
            }
        }
    }

    /// Determines the previous item ID.
    pub fn previous(&mut self) -> Option<&str> {
        if self.items.is_empty() {
            return None;
        }

        match self.repeat {
            QueueRepeatMode::One => self.current_id(),
            QueueRepeatMode::All => {
                if self.current_index == 0 {
                    self.current_index = self.items.len() - 1;
                } else {
                    self.current_index -= 1;
                }
                self.current_id()
            }
            QueueRepeatMode::Off => {
                if self.current_index > 0 {
                    self.current_index -= 1;
                    self.current_id()
                } else {
                    self.current_id()
                }
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_queue_navigation_and_repeat() {
        let mut q = PlayQueue::new();
        q.replace(vec!["1".into(), "2".into(), "3".into()], 0);
        assert_eq!(q.current_id(), Some("1"));

        assert_eq!(q.next(), Some("2"));
        assert_eq!(q.next(), Some("3"));
        assert_eq!(q.next(), None); // Off mode stops at end

        q.set_repeat_mode(QueueRepeatMode::All);
        assert_eq!(q.next(), Some("1")); // Wraps to beginning
    }

    #[test]
    fn test_queue_insert_next_and_remove() {
        let mut q = PlayQueue::new();
        q.replace(vec!["A".into(), "C".into()], 0);
        q.insert_next("B".into());
        assert_eq!(q.ids(), &["A", "B", "C"]);

        q.jump_to(1); // On B
        assert!(q.remove(1)); // Remove current
        assert_eq!(q.current_id(), Some("C"));
    }

    #[test]
    fn shuffle_restores_duplicate_occurrences_without_resurrecting_removed_entries() {
        let mut q = PlayQueue::new();
        q.replace(vec!["A".into(), "B".into(), "A".into(), "C".into()], 2);
        q.set_shuffled(true);
        q.move_item(0, 2);
        assert_eq!(q.current_index(), 2);
        let first_a = q.ids().iter().enumerate().find(|(i, id)| *i != 2 && *id == "A").unwrap().0;
        assert!(!q.remove(first_a));
        q.insert_next("A".into());
        q.append("D".into());
        q.set_shuffled(false);
        assert_eq!(q.ids(), &["B", "A", "C", "A", "D"]);
        assert_eq!(q.current_index(), 1);
    }
}
