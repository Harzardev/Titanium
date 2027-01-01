#ifndef TITANIUM_SYSTEM_H
#define TITANIUM_SYSTEM_H

#include "include/capi/cef_app_capi.h"
#include <stdint.h>

typedef struct {
   uint8_t* memory;
   size_t size;
   char name[1200];
#ifdef _WIN32
   void* file;
   void* section;
#else
   int file;
#endif
} shared_t;

int system_is_child(int argc, char** argv);
void system_arguments(cef_main_args_t* arguments, int argc, char** argv);
int system_variable(const char* name, char* text, int size);
void system_string(const char* text, cef_string_t* target);
void system_program(char* text, int size);
int system_share(shared_t* shared, const char* folder, unsigned number, size_t size);
void system_unshare(shared_t* shared);
int system_read(char* data, int size);
void system_write(const char* data, int size);
void system_start(void (*task)(void));
void system_leave_later(int millis);
void system_wait(int millis);
void system_lock(void);
void system_unlock(void);
int system_process(void);
int system_scan_code(int key);
int system_key_of(uint32_t letter, int* shift);

#endif
