#include "system.h"
#include <stdio.h>
#include <string.h>
#include <wchar.h>

static CRITICAL_SECTION section;

static int narrow(const wchar_t* text, char* target, int size) {
   int length = WideCharToMultiByte(CP_UTF8, 0, text, -1, target, size, NULL, NULL);
   if (length <= 0) {
      target[0] = 0;
   }
   return target[0] != 0;
}

static void widen(const char* text, wchar_t* target, int size) {
   if (MultiByteToWideChar(CP_UTF8, 0, text, -1, target, size) <= 0) {
      target[0] = 0;
   }
}

int system_is_child(int argc, char** argv) {
   return wcsstr(GetCommandLineW(), L"--type=") != NULL;
}

void system_arguments(cef_main_args_t* arguments, int argc, char** argv) {
   arguments->instance = GetModuleHandleW(NULL);
}

int system_variable(const char* name, char* text, int size) {
   wchar_t wide[2048], key[64];
   widen(name, key, 64);
   DWORD length = GetEnvironmentVariableW(key, wide, 2048);
   text[0] = 0;
   return length > 0 && length < 2048 && narrow(wide, text, size);
}

void system_string(const char* text, cef_string_t* target) {
   cef_string_utf8_to_utf16(text, strlen(text), target);
}

void system_program(char* text, int size) {
   wchar_t wide[2048];
   DWORD length = GetModuleFileNameW(NULL, wide, 2048);
   text[0] = 0;
   if (length > 0 && length < 2048) {
      narrow(wide, text, size);
   }
}

int system_share(shared_t* shared, const char* folder, unsigned number, size_t size) {
   wchar_t wide[1300];
   snprintf(shared->name, sizeof(shared->name), "%s\\frames-%lu-%u", folder, GetCurrentProcessId(), number);
   widen(shared->name, wide, 1300);
   HANDLE file = CreateFileW(
      wide, GENERIC_READ | GENERIC_WRITE, FILE_SHARE_READ | FILE_SHARE_WRITE | FILE_SHARE_DELETE, NULL, CREATE_ALWAYS, FILE_ATTRIBUTE_TEMPORARY | FILE_FLAG_DELETE_ON_CLOSE, NULL
   );
   if (file == INVALID_HANDLE_VALUE) {
      return 0;
   }
   HANDLE mapping = CreateFileMappingW(file, NULL, PAGE_READWRITE, (DWORD)((uint64_t)size >> 32), (DWORD)size, NULL);
   void* memory = mapping == NULL ? NULL : MapViewOfFile(mapping, FILE_MAP_ALL_ACCESS, 0, 0, size);
   if (memory == NULL) {
      if (mapping != NULL) {
         CloseHandle(mapping);
      }
      CloseHandle(file);
      return 0;
   }
   shared->file = file;
   shared->section = mapping;
   shared->memory = memory;
   shared->size = size;
   return 1;
}

void system_unshare(shared_t* shared) {
   if (shared->memory != NULL) {
      UnmapViewOfFile(shared->memory);
      CloseHandle(shared->section);
      CloseHandle(shared->file);
      shared->memory = NULL;
   }
}

int system_read(char* data, int size) {
   DWORD done = 0;
   return ReadFile(GetStdHandle(STD_INPUT_HANDLE), data, (DWORD)size, &done, NULL) ? (int)done : -1;
}

void system_write(const char* data, int size) {
   HANDLE output = GetStdHandle(STD_OUTPUT_HANDLE);
   while (size > 0) {
      DWORD done = 0;
      if (!WriteFile(output, data, (DWORD)size, &done, NULL) || done == 0) {
         return;
      }
      data += done;
      size -= (int)done;
   }
}

static DWORD WINAPI start(void* task) {
   ((void (*)(void))task)();
   return 0;
}

void system_start(void (*task)(void)) {
   HANDLE thread = CreateThread(NULL, 0, start, (void*)task, 0, NULL);
   if (thread != NULL) {
      CloseHandle(thread);
   }
}

static int patience;

static void leave(void) {
   Sleep((DWORD)patience);
   TerminateProcess(GetCurrentProcess(), 0);
}

void system_leave_later(int millis) {
   patience = millis;
   system_start(leave);
}

void system_wait(int millis) {
   Sleep((DWORD)millis);
}

void system_lock(void) {
   EnterCriticalSection(&section);
}

void system_unlock(void) {
   LeaveCriticalSection(&section);
}

int system_process(void) {
   return (int)GetCurrentProcessId();
}

int system_scan_code(int key) {
   UINT code = MapVirtualKeyW((UINT)key, MAPVK_VK_TO_VSC);
   int extended = key >= 0x21 && key <= 0x28 || key == 0x2D || key == 0x2E;
   return (int)(1 | code << 16 | (extended ? 1u << 24 : 0));
}

int system_key_of(uint32_t letter, int* shift) {
   SHORT found = letter < 0x10000 ? VkKeyScanW((WCHAR)letter) : -1;
   *shift = found != -1 && (found >> 8 & 1) != 0;
   return found == -1 || (found >> 8 & 6) != 0 ? 0 : found & 0xFF;
}

int titanium_main(int argc, char** argv);

int WINAPI WinMain(HINSTANCE instance, HINSTANCE before, LPSTR line, int show) {
   InitializeCriticalSection(&section);
   return titanium_main(0, NULL);
}
