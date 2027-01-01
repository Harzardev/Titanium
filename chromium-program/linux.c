#include "system.h"
#include <fcntl.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

static pthread_mutex_t mutex = PTHREAD_MUTEX_INITIALIZER;

int system_is_child(int argc, char** argv) {
   for (int i = 1; i < argc; i++) {
      if (strncmp(argv[i], "--type=", 7) == 0) {
         return 1;
      }
   }
   return 0;
}

void system_arguments(cef_main_args_t* arguments, int argc, char** argv) {
   arguments->argc = argc;
   arguments->argv = argv;
}

int system_variable(const char* name, char* text, int size) {
   const char* value = getenv(name);
   snprintf(text, size, "%s", value == NULL ? "" : value);
   return text[0] != 0;
}

void system_string(const char* text, cef_string_t* target) {
   cef_string_utf8_to_utf16(text, strlen(text), target);
}

void system_program(char* text, int size) {
   ssize_t length = readlink("/proc/self/exe", text, size - 1);
   text[length < 0 ? 0 : length] = 0;
}

int system_share(shared_t* shared, const char* folder, unsigned number, size_t size) {
   snprintf(shared->name, sizeof(shared->name), "%s/titanium-discord-%d-%u", access("/dev/shm", W_OK) == 0 ? "/dev/shm" : folder, (int)getpid(), number);
   shared->file = open(shared->name, O_RDWR | O_CREAT | O_EXCL | O_CLOEXEC, 0600);
   if (shared->file < 0 || ftruncate(shared->file, (off_t)size) != 0) {
      return 0;
   }
   shared->memory = mmap(NULL, size, PROT_READ | PROT_WRITE, MAP_SHARED, shared->file, 0);
   shared->size = size;
   if (shared->memory == MAP_FAILED) {
      shared->memory = NULL;
      return 0;
   }
   return 1;
}

void system_unshare(shared_t* shared) {
   if (shared->memory != NULL) {
      munmap(shared->memory, shared->size);
      close(shared->file);
      unlink(shared->name);
      shared->memory = NULL;
   }
}

int system_read(char* data, int size) {
   return (int)read(0, data, size);
}

void system_write(const char* data, int size) {
   while (size > 0) {
      ssize_t done = write(1, data, size);
      if (done <= 0) {
         return;
      }
      data += done;
      size -= (int)done;
   }
}

static void* start(void* task) {
   ((void (*)(void))task)();
   return NULL;
}

void system_start(void (*task)(void)) {
   pthread_t thread;
   pthread_create(&thread, NULL, start, (void*)task);
   pthread_detach(thread);
}

static int patience;

static void leave(void) {
   system_wait(patience);
   _exit(0);
}

void system_leave_later(int millis) {
   patience = millis;
   system_start(leave);
}

void system_wait(int millis) {
   usleep((useconds_t)millis * 1000);
}

void system_lock(void) {
   pthread_mutex_lock(&mutex);
}

void system_unlock(void) {
   pthread_mutex_unlock(&mutex);
}

int system_process(void) {
   return (int)getpid();
}

int system_scan_code(int key) {
   static const unsigned char letters[] = {38, 56, 54, 40, 26, 41, 42, 43, 31, 44, 45, 46, 58, 57, 32, 33, 24, 27, 39, 28, 30, 55, 25, 53, 29, 52};
   if (key >= 'A' && key <= 'Z') {
      return letters[key - 'A'];
   }
   if (key >= '1' && key <= '9') {
      return 10 + key - '1';
   }
   switch (key) {
      case '0': return 19;
      case 0x08: return 22;
      case 0x09: return 23;
      case 0x0D: return 36;
      case 0x10: return 50;
      case 0x11: return 37;
      case 0x12: return 64;
      case 0x1B: return 9;
      case 0x20: return 65;
      case 0x21: return 112;
      case 0x22: return 117;
      case 0x23: return 115;
      case 0x24: return 110;
      case 0x25: return 113;
      case 0x26: return 111;
      case 0x27: return 114;
      case 0x28: return 116;
      case 0x2D: return 118;
      case 0x2E: return 119;
      case 0xBA: return 47;
      case 0xBB: return 21;
      case 0xBC: return 59;
      case 0xBD: return 20;
      case 0xBE: return 60;
      case 0xBF: return 61;
      case 0xC0: return 49;
      case 0xDB: return 34;
      case 0xDC: return 51;
      case 0xDD: return 35;
      case 0xDE: return 48;
      default: return 0;
   }
}

int system_key_of(uint32_t letter, int* shift) {
   static const char plain[] = " 1234567890;=,-./`[\\]'";
   static const char upper[] = " !@#$%^&*():+<_>?~{|}\"";
   static const unsigned char keys[] = {0x20, '1', '2', '3', '4', '5', '6', '7', '8', '9', '0', 0xBA, 0xBB, 0xBC, 0xBD, 0xBE, 0xBF, 0xC0, 0xDB, 0xDC, 0xDD, 0xDE};
   *shift = 0;
   if (letter >= 'a' && letter <= 'z') {
      return (int)letter - 32;
   }
   if (letter >= 'A' && letter <= 'Z') {
      *shift = 1;
      return (int)letter;
   }
   for (int i = 0; i < (int)sizeof(keys); i++) {
      if (letter == (unsigned char)plain[i]) {
         return keys[i];
      }
      if (letter == (unsigned char)upper[i]) {
         *shift = 1;
         return keys[i];
      }
   }
   return 0;
}

int titanium_main(int argc, char** argv);

int main(int argc, char** argv) {
   return titanium_main(argc, argv);
}
