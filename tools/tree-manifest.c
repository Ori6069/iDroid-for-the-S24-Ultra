// SPDX-License-Identifier: GPL-3.0-or-later

// What a tar archive of the app's data leaves out, and whether a copy is whole
// (scripts/move-data.sh): runs on the device as the app's user.
//   tree-manifest list DIR         a line for everything under DIR: its type, mode, time, size, a
//                                  hash of its contents (or a link's target) and its extended
//                                  attributes, where ikernel keeps what iOS set (its modes, its flags)
//   tree-manifest apply DIR <LIST  gives the copy under DIR those attributes, modes and times
// Sockets are left out: they belong to a running system.
#define _GNU_SOURCE
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/xattr.h>
#include <unistd.h>

static int failures;
static uint64_t buf[1 << 17];

static void fail(const char* what, const char* path) {
  fprintf(stderr, "%s: %s: %s\n", what, path, strerror(errno));
  failures++;
}

static void hex(const void* data, size_t n) {
  const unsigned char* p = data;
  for (size_t i = 0; i < n; i++) printf("%02x", p[i]);
}

static size_t unhex(const char* s, unsigned char* out, size_t max) {
  size_t n = 0;
  unsigned v;
  while (n < max && s[0] && s[1] && sscanf(s, "%2x", &v) == 1) out[n++] = (unsigned char)v, s += 2;
  return n;
}

// FNV-1a over 64-bit words with a mixing shift: to notice a wrong copy, not an attacker.
static uint64_t mix(uint64_t h, const void* data, size_t n) {
  const unsigned char* p = data;
  for (; n >= 8; p += 8, n -= 8) {
    uint64_t w;
    memcpy(&w, p, 8);
    h = (h ^ w) * 0x100000001b3ull;
    h ^= h >> 29;
  }
  for (; n; p++, n--) h = (h ^ *p) * 0x100000001b3ull;
  return h;
}

static int by_name(const void* a, const void* b) { return strcmp(*(char* const*)a, *(char* const*)b); }

static void attributes(const char* path) {
  static char names[65536];
  static char value[65536];
  char* sorted[512];
  int count = 0;
  ssize_t n = listxattr(path, names, sizeof names);
  if (n < 0) { fail("listxattr", path); return; }
  for (char* p = names; p < names + n && count < 512; p += strlen(p) + 1)
    if (!strncmp(p, "user.", 5)) sorted[count++] = p;
  qsort(sorted, count, sizeof *sorted, by_name);
  for (int i = 0; i < count; i++) {
    ssize_t v = getxattr(path, sorted[i], value, sizeof value);
    if (v < 0) { fail("getxattr", path); continue; }
    putchar(' ');
    hex(sorted[i], strlen(sorted[i]));
    putchar('=');
    hex(value, (size_t)v);
  }
}

static void list(const char* path, const char* name) {
  struct stat st;
  if (lstat(path, &st)) { fail("lstat", path); return; }
  if (S_ISSOCK(st.st_mode)) return;
  char type = S_ISDIR(st.st_mode) ? 'd' : S_ISREG(st.st_mode) ? 'f' : S_ISLNK(st.st_mode) ? 'l' : S_ISFIFO(st.st_mode) ? 'p' : '?';
  uint64_t h = 0xcbf29ce484222325ull;
  if (type == 'l') {
    ssize_t n = readlink(path, (char*)buf, sizeof buf);
    if (n < 0) { fail("readlink", path); return; }
    h = mix(h, buf, (size_t)n);
  } else if (type == 'f') {
    int fd = open(path, O_RDONLY | O_NOFOLLOW | O_CLOEXEC);
    if (fd < 0) { fail("open", path); return; }
    for (;;) {
      size_t have = 0;
      ssize_t n = 0;
      while (have < sizeof buf && (n = read(fd, (char*)buf + have, sizeof buf - have)) > 0) have += (size_t)n;
      if (n < 0) { fail("read", path); break; }
      if (!have) break;
      h = mix(h, buf, have);
      if (have < sizeof buf) break;
    }
    close(fd);
  }
  printf("%c %o %lld %lld %016llx ", type, st.st_mode & 07777, type == 'f' ? (long long)st.st_mtime : 0LL,
         type == 'f' ? (long long)st.st_size : 0LL, (unsigned long long)h);
  if (*name) hex(name, strlen(name)); else putchar('-');
  if (type == 'd' || type == 'f') attributes(path);
  putchar('\n');
  if (type != 'd') return;
  DIR* d = opendir(path);
  if (!d) { fail("opendir", path); return; }
  char** all = NULL;
  size_t count = 0, room = 0;
  for (struct dirent* e; (e = readdir(d));) {
    if (!strcmp(e->d_name, ".") || !strcmp(e->d_name, "..")) continue;
    if (count == room) all = realloc(all, (room = room ? room * 2 : 64) * sizeof *all);
    all[count++] = strdup(e->d_name);
  }
  closedir(d);
  qsort(all, count, sizeof *all, by_name);
  for (size_t i = 0; i < count; i++) {
    char *p, *n;
    if (asprintf(&p, "%s/%s", path, all[i]) < 0 || asprintf(&n, "%s%s%s", name, *name ? "/" : "", all[i]) < 0) abort();
    list(p, n);
    free(p), free(n), free(all[i]);
  }
  free(all);
}

static void apply(const char* dir) {
  char* line = NULL;
  size_t room = 0;
  static unsigned char name[8192], key[512], value[65536];
  for (ssize_t n; (n = getline(&line, &room, stdin)) > 0;) {
    if (line[n - 1] == '\n') line[n - 1] = 0;
    char type;
    unsigned mode;
    long long mtime, size;
    unsigned long long h;
    int at = 0;
    if (sscanf(line, "%c %o %lld %lld %llx %n", &type, &mode, &mtime, &size, &h, &at) < 5 || !at) {
      fprintf(stderr, "not a manifest line\n");
      exit(1);
    }
    char* word = strtok(line + at, " ");
    if (!word) continue;
    size_t len = *word == '-' ? 0 : unhex(word, name, sizeof name - 1);
    name[len] = 0;
    char* path;
    if (asprintf(&path, "%s%s%s", dir, len ? "/" : "", name) < 0) abort();
    if (type == 'd' || type == 'f') {
      char* attrs = strtok(NULL, "");
      if (attrs && chmod(path, (mode | 0600) & 07777)) fail("chmod", path);
      for (char* a = attrs ? strtok(attrs, " ") : NULL; a; a = strtok(NULL, " ")) {
        char* eq = strchr(a, '=');
        if (!eq) continue;
        *eq = 0;
        key[unhex(a, key, sizeof key - 1)] = 0;
        size_t v = unhex(eq + 1, value, sizeof value);
        if (setxattr(path, (char*)key, value, v, 0)) fail("setxattr", path);
      }
      if (chmod(path, mode)) fail("chmod", path);
      if (type == 'f') {
        struct timespec t[2] = {{0, UTIME_OMIT}, {mtime, 0}};
        if (utimensat(AT_FDCWD, path, t, AT_SYMLINK_NOFOLLOW)) fail("utimensat", path);
      }
    }
    free(path);
  }
  free(line);
}

int main(int argc, char** argv) {
  if (argc != 3) { fprintf(stderr, "usage: tree-manifest list|apply DIR\n"); return 2; }
  if (!strcmp(argv[1], "list")) list(argv[2], "");
  else if (!strcmp(argv[1], "apply")) apply(argv[2]);
  else return 2;
  if (fflush(stdout) || ferror(stdout)) return 1;
  return failures != 0;
}
