#include "system.h"
#include "include/capi/cef_browser_capi.h"
#include "include/capi/cef_client_capi.h"
#include "include/capi/cef_drag_data_capi.h"
#include "include/capi/cef_task_capi.h"
#include "include/cef_api_hash.h"
#include <stdatomic.h>
#include <stddef.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define MAGIC 0x54694632
#define DATA 4096
#define SLOTS 3
#define PAST 32
#define LATEST 1
#define READING 2
#define SIZES 8
#define RING 32
#define RATE 60
#define LEFT_BUTTON 0
#define MIDDLE_BUTTON 1
#define RIGHT_BUTTON 2
#define ABORTED -3
#define PAGES 2
#define DISCORD 0
#define YOUTUBE 1
#define ANSWER "titanium:"
#define SETTLE 120
#define SPARE 4

typedef struct {
   int left;
   int top;
   int right;
   int bottom;
} box_t;

typedef struct line_t {
   struct line_t* next;
   char text[];
} line_t;

static char data_folder[1024], frames_folder[1024];
static int voice, closing, ready;
static line_t *first_line, *last_line;
static unsigned shared_number;

typedef struct {
   cef_client_t client;
   cef_render_handler_t render;
   cef_life_span_handler_t life;
   cef_display_handler_t display;
   cef_load_handler_t load;
   cef_request_handler_t request;
   cef_context_menu_handler_t menu;
   cef_permission_handler_t permission;
   cef_download_handler_t download;
   cef_jsdialog_handler_t dialog;
   cef_task_t watch;
   int number;
   int width, height;
   double scale;
   int visible, rate, wanted, opening, leaving, buttons, failed, whole, pointer;
   cef_browser_t* browser;
   cef_browser_host_t* host;
   shared_t shared;
   size_t slot_size;
   unsigned sequence;
   uint32_t* picture;
   int picture_width, picture_height;
   box_t stale[SLOTS];
   cef_string_utf8_t chosen;
   uint32_t* popup;
   cef_rect_t popup_place;
   int popup_width, popup_height, popup_shown;
   cef_drag_data_t* dragged;
   cef_drag_operations_mask_t drag_allowed, drag_wanted;
} page_t;

static page_t pages[PAGES];
static char homes[PAGES][1024], home_hosts[PAGES][256];

#define PAGE(self, part) ((page_t*)((char*)(self) - offsetof(page_t, part)))

static void CEF_CALLBACK keep(cef_base_ref_counted_t* self) {
}

static int CEF_CALLBACK let_go(cef_base_ref_counted_t* self) {
   return 0;
}

static int CEF_CALLBACK is_kept(cef_base_ref_counted_t* self) {
   return 1;
}

static void base(void* target, size_t size) {
   cef_base_ref_counted_t* start = target;
   start->size = size;
   start->add_ref = keep;
   start->release = let_go;
   start->has_one_ref = is_kept;
   start->has_at_least_one_ref = is_kept;
}

static void done(void* object) {
   if (object != NULL) {
      cef_base_ref_counted_t* start = object;
      start->release(start);
   }
}

static void say(int page, char kind, const char* text) {
   static const char digits[] = "0123456789abcdef";
   size_t length = text == NULL ? 0 : strlen(text);
   char* line = malloc(length * 2 + 5);
   size_t at = 0;
   if (line == NULL) {
      return;
   }
   line[at++] = kind;
   line[at++] = (char)('0' + page);
   line[at++] = ' ';
   for (size_t i = 0; i < length; i++) {
      line[at++] = digits[(unsigned char)text[i] >> 4];
      line[at++] = digits[(unsigned char)text[i] & 15];
   }
   line[at++] = '\n';
   system_write(line, (int)at);
   free(line);
}

static void say_string(int page, char kind, const cef_string_t* text) {
   cef_string_utf8_t narrow = {0};
   if (text != NULL && text->str != NULL) {
      cef_string_utf16_to_utf8(text->str, text->length, &narrow);
   }
   say(page, kind, narrow.str == NULL ? "" : narrow.str);
   cef_string_utf8_clear(&narrow);
}

static int digit(char letter) {
   return letter >= '0' && letter <= '9' ? letter - '0' : letter >= 'a' && letter <= 'f' ? letter - 'a' + 10 : -1;
}

static void unpack(const char* text, char* target, int size) {
   int at = 0;
   while (at < size - 1 && digit(text[0]) >= 0 && digit(text[1]) >= 0) {
      target[at++] = (char)(digit(text[0]) << 4 | digit(text[1]));
      text += 2;
   }
   target[at] = 0;
}

static void host_of(const char* address, char* target, int size) {
   const char* start = strstr(address, "://");
   int at = 0;
   start = start == NULL ? address : start + 3;
   while (at < size - 1 && start[at] != 0 && start[at] != '/' && start[at] != '?' && start[at] != '#') {
      target[at] = start[at] >= 'A' && start[at] <= 'Z' ? (char)(start[at] + 32) : start[at];
      at++;
   }
   target[at] = 0;
}

static int ends_with(const char* text, const char* end) {
   size_t length = strlen(text), size = strlen(end);
   return length >= size && strcmp(text + length - size, end) == 0;
}

static int belongs(const char* name, const char* site) {
   size_t length = strlen(name), size = strlen(site);
   return strcmp(name, site) == 0 || length > size && name[length - size - 1] == '.' && ends_with(name, site);
}

static int is_home(const page_t* page, const char* address) {
   char name[256];
   if (strncmp(address, "http://", 7) != 0 && strncmp(address, "https://", 8) != 0) {
      return strncmp(address, "about:", 6) == 0;
   }
   host_of(address, name, sizeof(name));
   if (strcmp(name, home_hosts[page->number]) == 0) {
      return 1;
   }
   return page->number == DISCORD ? belongs(name, "discord.com") || belongs(name, "discordapp.com") : belongs(name, "youtube.com") || strcmp(name, "youtu.be") == 0;
}

static void leave_for(const page_t* page, const cef_string_t* address) {
   say_string(page->number, 'O', address);
}

static void grow(box_t* box, int left, int top, int right, int bottom) {
   if (right <= left || bottom <= top) {
      return;
   }
   if (box->right <= box->left) {
      *box = (box_t){left, top, right, bottom};
      return;
   }
   box->left = left < box->left ? left : box->left;
   box->top = top < box->top ? top : box->top;
   box->right = right > box->right ? right : box->right;
   box->bottom = bottom > box->bottom ? bottom : box->bottom;
}

static atomic_int* header(const page_t* page, int index) {
   return (atomic_int*)page->shared.memory + index;
}

static int share(page_t* page, size_t needed) {
   shared_t next = {0};
   size_t size = (needed + needed / 4 + 65535) & ~(size_t)65535;
   if (page->shared.memory != NULL && page->slot_size >= needed && page->slot_size <= needed * SPARE) {
      return 1;
   }
   if (!system_share(&next, frames_folder, shared_number++, DATA + size * SLOTS)) {
      say(page->number, 'E', "The pictures cannot be shared");
      return 0;
   }
   system_unshare(&page->shared);
   page->shared = next;
   page->slot_size = size;
   page->sequence = 0;
   atomic_store(header(page, READING), -1);
   atomic_store(header(page, LATEST), -1);
   atomic_store(header(page, 3), (int)size);
   atomic_store(header(page, 0), MAGIC);
   for (int i = 0; i < SLOTS; i++) {
      page->stale[i] = (box_t){0, 0, page->picture_width, page->picture_height};
   }
   say(page->number, 'M', page->shared.name);
   return 1;
}

static void copy(uint32_t* target, const uint32_t* source, box_t box, int row) {
   for (int y = box.top; y < box.bottom; y++) {
      memcpy(target + (size_t)y * row + box.left, source + (size_t)y * row + box.left, (size_t)(box.right - box.left) * 4);
   }
}

static void turn_colors(uint32_t* restrict target, const uint32_t* restrict source, int count) {
   for (int i = 0; i < count; i++) {
      uint32_t color = source[i];
      target[i] = 0xFF000000u | (color & 0x0000FF00u) | (color >> 16 & 0xFFu) | (color & 0xFFu) << 16;
   }
}

static box_t popup_box(const page_t* page) {
   box_t box = {(int)(page->popup_place.x * page->scale), (int)(page->popup_place.y * page->scale), 0, 0};
   box.right = box.left + page->popup_width;
   box.bottom = box.top + page->popup_height;
   box.left = box.left < 0 ? 0 : box.left;
   box.top = box.top < 0 ? 0 : box.top;
   box.right = box.right > page->picture_width ? page->picture_width : box.right;
   box.bottom = box.bottom > page->picture_height ? page->picture_height : box.bottom;
   return box;
}

static void publish(page_t* page, box_t changed) {
   if (page->picture == NULL || changed.right <= changed.left || !share(page, (size_t)page->picture_width * page->picture_height * 4)) {
      return;
   }
   int now = atomic_load(header(page, LATEST)), reading = atomic_load(header(page, READING)), slot = 0, wide = page->picture_width;
   while (now >= 0 && slot == (now & 3) || slot == reading) {
      slot++;
   }
   for (int i = 0; i < SLOTS; i++) {
      grow(&page->stale[i], changed.left, changed.top, changed.right, changed.bottom);
   }
   uint32_t* target = (uint32_t*)(page->shared.memory + DATA + page->slot_size * slot);
   copy(target, page->picture, page->stale[slot], wide);
   page->stale[slot] = (box_t){0};
   if (page->popup_shown && page->popup != NULL) {
      box_t place = popup_box(page);
      int left = (int)(page->popup_place.x * page->scale), top = (int)(page->popup_place.y * page->scale);
      for (int y = place.top; y < place.bottom; y++) {
         memcpy(
            target + (size_t)y * wide + place.left, page->popup + (size_t)(y - top) * page->popup_width + (place.left - left),
            (size_t)(place.right > place.left ? place.right - place.left : 0) * 4
         );
      }
      grow(&page->stale[slot], place.left, place.top, place.right, place.bottom);
   }
   page->sequence = (page->sequence + 1) & 0x1FFFFFFF;
   int ring = RING + (int)(page->sequence % PAST) * 5;
   atomic_store(header(page, ring), -1);
   atomic_store(header(page, ring + 1), changed.left);
   atomic_store(header(page, ring + 2), changed.top);
   atomic_store(header(page, ring + 3), changed.right);
   atomic_store(header(page, ring + 4), changed.bottom);
   atomic_store(header(page, ring), (int)page->sequence);
   atomic_store(header(page, SIZES + slot * 2), wide);
   atomic_store(header(page, SIZES + slot * 2 + 1), page->picture_height);
   atomic_store(header(page, LATEST), (int)(page->sequence << 2 | (unsigned)slot));
}

static void CEF_CALLBACK view_rect(cef_render_handler_t* self, cef_browser_t* source, cef_rect_t* rect) {
   page_t* page = PAGE(self, render);
   *rect = (cef_rect_t){0, 0, page->width, page->height};
   done(source);
}

static int CEF_CALLBACK screen_info(cef_render_handler_t* self, cef_browser_t* source, cef_screen_info_t* info) {
   page_t* page = PAGE(self, render);
   info->device_scale_factor = (float)page->scale;
   info->depth = 24;
   info->depth_per_component = 8;
   info->is_monochrome = 0;
   info->rect = (cef_rect_t){0, 0, page->width, page->height};
   info->available_rect = info->rect;
   done(source);
   return 1;
}

static int CEF_CALLBACK screen_point(cef_render_handler_t* self, cef_browser_t* source, int x, int y, int* screen_x, int* screen_y) {
   *screen_x = x;
   *screen_y = y;
   done(source);
   return 1;
}

static void CEF_CALLBACK popup_show(cef_render_handler_t* self, cef_browser_t* source, int show) {
   page_t* page = PAGE(self, render);
   box_t place = popup_box(page);
   page->popup_shown = show;
   if (!show) {
      publish(page, place);
   }
   done(source);
}

static void CEF_CALLBACK popup_size(cef_render_handler_t* self, cef_browser_t* source, const cef_rect_t* rect) {
   PAGE(self, render)->popup_place = *rect;
   done(source);
}

static void CEF_CALLBACK paint(cef_render_handler_t* self, cef_browser_t* source, cef_paint_element_type_t type, size_t count, cef_rect_t const* changes, const void* pixels, int wide, int high) {
   page_t* page = PAGE(self, render);
   const uint32_t* from = pixels;
   box_t changed = {0};
   if (type == PET_POPUP) {
      uint32_t* next = realloc(page->popup, (size_t)wide * high * 4);
      if (next != NULL) {
         page->popup = next;
         page->popup_width = wide;
         page->popup_height = high;
         turn_colors(next, from, wide * high);
         publish(page, popup_box(page));
      }
      done(source);
      return;
   }
   if (page->picture == NULL || wide != page->picture_width || high != page->picture_height) {
      uint32_t* next = realloc(page->picture, (size_t)wide * high * 4);
      if (next == NULL) {
         done(source);
         return;
      }
      page->picture = next;
      page->picture_width = wide;
      page->picture_height = high;
      turn_colors(next, from, wide * high);
      grow(&changed, 0, 0, wide, high);
      for (int i = 0; i < SLOTS; i++) {
         page->stale[i] = changed;
      }
   } else {
      for (size_t i = 0; i < count; i++) {
         int left = changes[i].x < 0 ? 0 : changes[i].x, top = changes[i].y < 0 ? 0 : changes[i].y, right = changes[i].x + changes[i].width, bottom = changes[i].y + changes[i].height;
         right = right > wide ? wide : right;
         bottom = bottom > high ? high : bottom;
         for (int y = top; y < bottom && right > left; y++) {
            turn_colors(page->picture + (size_t)y * wide + left, from + (size_t)y * wide + left, right - left);
         }
         grow(&changed, left, top, right, bottom);
      }
   }
   publish(page, changed);
   done(source);
}

static cef_mouse_event_t mouse(const page_t* page, int x, int y, int modifiers) {
   cef_mouse_event_t event = {0};
   event.x = x;
   event.y = y;
   event.modifiers = (uint32_t)(modifiers | page->buttons);
   return event;
}

static int CEF_CALLBACK start_dragging(cef_render_handler_t* self, cef_browser_t* source, cef_drag_data_t* data, cef_drag_operations_mask_t allowed, int x, int y) {
   page_t* page = PAGE(self, render);
   if (page->dragged != NULL) {
      done(page->dragged);
   }
   page->dragged = data;
   page->drag_allowed = allowed;
   page->drag_wanted = DRAG_OPERATION_NONE;
   if (page->host != NULL) {
      cef_mouse_event_t event = mouse(page, x, y, 0);
      data->reset_file_contents(data);
      data->base.add_ref(&data->base);
      page->host->drag_target_drag_enter(page->host, data, &event, allowed);
      page->host->drag_target_drag_over(page->host, &event, allowed);
   }
   done(source);
   return 1;
}

static void CEF_CALLBACK drag_cursor(cef_render_handler_t* self, cef_browser_t* source, cef_drag_operations_mask_t operation) {
   PAGE(self, render)->drag_wanted = operation;
   done(source);
}

static void CEF_CALLBACK selection_changed(cef_render_handler_t* self, cef_browser_t* source, const cef_string_t* text, const cef_range_t* range) {
   page_t* page = PAGE(self, render);
   cef_string_utf8_clear(&page->chosen);
   if (text != NULL && text->str != NULL) {
      cef_string_utf16_to_utf8(text->str, text->length, &page->chosen);
   }
   done(source);
}

static int is_way_out(const char* address) {
   const char* path = strstr(address, "://");
   path = path == NULL ? NULL : strchr(path + 3, '/');
   return path != NULL && strncmp(path, "/redirect", 9) == 0;
}

static void visit(page_t* page, const cef_string_t* address) {
   cef_string_utf8_t narrow = {0};
   int inside = 0;
   if (address != NULL && address->str != NULL) {
      cef_string_utf16_to_utf8(address->str, address->length, &narrow);
      inside = page->number == YOUTUBE && narrow.str != NULL && is_home(page, narrow.str) && !is_way_out(narrow.str);
      cef_string_utf8_clear(&narrow);
   }
   if (inside && page->browser != NULL) {
      cef_frame_t* frame = page->browser->get_main_frame(page->browser);
      if (frame != NULL) {
         frame->load_url(frame, address);
         done(frame);
      }
   } else {
      leave_for(page, address);
   }
}

static int CEF_CALLBACK before_popup(
   cef_life_span_handler_t* self, cef_browser_t* source, cef_frame_t* frame, int number, const cef_string_t* address, const cef_string_t* name, cef_window_open_disposition_t place, int gesture,
   const cef_popup_features_t* features, cef_window_info_t* window, cef_client_t** client, cef_browser_settings_t* settings, cef_dictionary_value_t** extra, int* no_access
) {
   page_t* page = PAGE(self, life);
   if (page->number == DISCORD || gesture) {
      visit(page, address);
   }
   done(source);
   done(frame);
   return 1;
}

static void show(page_t* page) {
   page->host->was_hidden(page->host, page->visible == 0);
   page->host->set_focus(page->host, page->visible == 1);
}

static void CEF_CALLBACK after_created(cef_life_span_handler_t* self, cef_browser_t* source) {
   page_t* page = PAGE(self, life);
   page->opening = 0;
   if (page->browser != NULL) {
      done(source);
      return;
   }
   page->browser = source;
   page->host = source->get_host(source);
   if (closing || page->leaving) {
      page->host->close_browser(page->host, 1);
      return;
   }
   page->host->set_windowless_frame_rate(page->host, page->rate);
   show(page);
   say(page->number, 'R', "");
}

static int CEF_CALLBACK do_close(cef_life_span_handler_t* self, cef_browser_t* source) {
   done(source);
   return 0;
}

static void open_page(page_t* page);

static int is_empty(void) {
   for (int i = 0; i < PAGES; i++) {
      if (pages[i].browser != NULL || pages[i].opening) {
         return 0;
      }
   }
   return 1;
}

static void empty(page_t* page) {
   system_unshare(&page->shared);
   page->slot_size = 0;
   free(page->picture);
   page->picture = NULL;
   page->picture_width = page->picture_height = 0;
   free(page->popup);
   page->popup = NULL;
   page->popup_shown = page->popup_width = page->popup_height = 0;
   if (page->dragged != NULL) {
      done(page->dragged);
      page->dragged = NULL;
   }
   cef_string_utf8_clear(&page->chosen);
   page->buttons = page->failed = page->whole = page->leaving = 0;
   page->pointer = -1;
}

static void CEF_CALLBACK before_close(cef_life_span_handler_t* self, cef_browser_t* source) {
   page_t* page = PAGE(self, life);
   if (page->host != NULL) {
      done(page->host);
      page->host = NULL;
   }
   if (page->browser != NULL) {
      done(page->browser);
      page->browser = NULL;
   }
   empty(page);
   done(source);
   say(page->number, 'Z', "");
   if (closing && is_empty()) {
      cef_quit_message_loop();
   } else if (!closing && page->wanted) {
      open_page(page);
   }
}

static void CEF_CALLBACK address_change(cef_display_handler_t* self, cef_browser_t* source, cef_frame_t* frame, const cef_string_t* address) {
   if (frame->is_main(frame)) {
      say_string(PAGE(self, display)->number, 'A', address);
   }
   done(source);
   done(frame);
}

static void CEF_CALLBACK title_change(cef_display_handler_t* self, cef_browser_t* source, const cef_string_t* title) {
   say_string(PAGE(self, display)->number, 'T', title);
   done(source);
}

static void CEF_CALLBACK whole_change(cef_display_handler_t* self, cef_browser_t* source, int whole) {
   page_t* page = PAGE(self, display);
   page->whole = whole;
   say(page->number, 'F', whole ? "1" : "0");
   done(source);
}

static int CEF_CALLBACK cursor_change(cef_display_handler_t* self, cef_browser_t* source, cef_cursor_handle_t cursor, cef_cursor_type_t type, const cef_cursor_info_t* info) {
   page_t* page = PAGE(self, display);
   if ((int)type != page->pointer) {
      char text[16];
      page->pointer = (int)type;
      snprintf(text, sizeof(text), "%d", page->pointer);
      say(page->number, 'C', text);
   }
   done(source);
   return 1;
}

static int CEF_CALLBACK console_message(cef_display_handler_t* self, cef_browser_t* source, cef_log_severity_t level, const cef_string_t* message, const cef_string_t* from, int line) {
   page_t* page = PAGE(self, display);
   if (page->number == YOUTUBE && message != NULL && message->length == sizeof(ANSWER)) {
      cef_string_utf8_t narrow = {0};
      cef_string_utf16_to_utf8(message->str, message->length, &narrow);
      if (narrow.str != NULL && strncmp(narrow.str, ANSWER, sizeof(ANSWER) - 1) == 0) {
         say(page->number, 'I', narrow.str + sizeof(ANSWER) - 1);
      }
      cef_string_utf8_clear(&narrow);
   }
   done(source);
   return 1;
}

static void CEF_CALLBACK load_start(cef_load_handler_t* self, cef_browser_t* source, cef_frame_t* frame, cef_transition_type_t transition) {
   if (frame->is_main(frame)) {
      PAGE(self, load)->failed = 0;
   }
   done(source);
   done(frame);
}

static void CEF_CALLBACK load_end(cef_load_handler_t* self, cef_browser_t* source, cef_frame_t* frame, int status) {
   page_t* page = PAGE(self, load);
   if (frame->is_main(frame) && !page->failed) {
      say(page->number, 'L', "");
   }
   done(source);
   done(frame);
}

static void CEF_CALLBACK load_error(cef_load_handler_t* self, cef_browser_t* source, cef_frame_t* frame, cef_errorcode_t code, const cef_string_t* text, const cef_string_t* address) {
   page_t* page = PAGE(self, load);
   if (frame->is_main(frame) && code != ABORTED) {
      page->failed = 1;
      say_string(page->number, 'N', text);
   }
   done(source);
   done(frame);
}

static int CEF_CALLBACK before_browse(cef_request_handler_t* self, cef_browser_t* source, cef_frame_t* frame, cef_request_t* request, int gesture, int redirect) {
   page_t* page = PAGE(self, request);
   int stop = 0;
   if (frame->is_main(frame)) {
      cef_string_userfree_t address = request->get_url(request);
      cef_string_utf8_t narrow = {0};
      if (address != NULL) {
         cef_string_utf16_to_utf8(address->str, address->length, &narrow);
         if (narrow.str != NULL && !is_home(page, narrow.str)) {
            stop = 1;
            leave_for(page, address);
         }
         cef_string_utf8_clear(&narrow);
         cef_string_userfree_free(address);
      }
   }
   done(source);
   done(frame);
   done(request);
   return stop;
}

static int CEF_CALLBACK open_from_tab(cef_request_handler_t* self, cef_browser_t* source, cef_frame_t* frame, const cef_string_t* address, cef_window_open_disposition_t place, int gesture) {
   visit(PAGE(self, request), address);
   done(source);
   done(frame);
   return 1;
}

static void CEF_CALLBACK page_ended(cef_request_handler_t* self, cef_browser_t* source, cef_termination_status_t status, int code, const cef_string_t* text) {
   if (!closing && !PAGE(self, request)->leaving) {
      source->reload(source);
   }
   done(source);
}

static void CEF_CALLBACK before_menu(cef_context_menu_handler_t* self, cef_browser_t* source, cef_frame_t* frame, cef_context_menu_params_t* place, cef_menu_model_t* menu) {
   menu->clear(menu);
   done(source);
   done(frame);
   done(place);
   done(menu);
}

static int CEF_CALLBACK media_request(cef_permission_handler_t* self, cef_browser_t* source, cef_frame_t* frame, const cef_string_t* origin, uint32_t wanted, cef_media_access_callback_t* callback) {
   int allowed = voice && PAGE(self, permission)->number == DISCORD;
   callback->cont(callback, allowed ? wanted & CEF_MEDIA_PERMISSION_DEVICE_AUDIO_CAPTURE : CEF_MEDIA_PERMISSION_NONE);
   done(source);
   done(frame);
   done(callback);
   return 1;
}

static int CEF_CALLBACK permission_prompt(cef_permission_handler_t* self, cef_browser_t* source, uint64_t number, const cef_string_t* origin, uint32_t wanted, cef_permission_prompt_callback_t* callback) {
   callback->cont(callback, (wanted & ~(uint32_t)CEF_PERMISSION_TYPE_CLIPBOARD) == 0 ? CEF_PERMISSION_RESULT_ACCEPT : CEF_PERMISSION_RESULT_DENY);
   done(source);
   done(callback);
   return 1;
}

static int CEF_CALLBACK can_download(cef_download_handler_t* self, cef_browser_t* source, const cef_string_t* address, const cef_string_t* method) {
   done(source);
   return PAGE(self, download)->number == DISCORD;
}

static int CEF_CALLBACK before_download(cef_download_handler_t* self, cef_browser_t* source, cef_download_item_t* item, const cef_string_t* name, cef_before_download_callback_t* callback) {
   callback->cont(callback, name, 1);
   done(source);
   done(item);
   done(callback);
   return 1;
}

static void CEF_CALLBACK download_updated(cef_download_handler_t* self, cef_browser_t* source, cef_download_item_t* item, cef_download_item_callback_t* callback) {
   done(source);
   done(item);
   done(callback);
}

static int CEF_CALLBACK js_dialog(
   cef_jsdialog_handler_t* self, cef_browser_t* source, const cef_string_t* origin, cef_jsdialog_type_t type, const cef_string_t* text, const cef_string_t* answer, cef_jsdialog_callback_t* callback, int* suppress
) {
   *suppress = 1;
   done(source);
   done(callback);
   return 0;
}

static int CEF_CALLBACK leave_dialog(cef_jsdialog_handler_t* self, cef_browser_t* source, const cef_string_t* text, int reload, cef_jsdialog_callback_t* callback) {
   callback->cont(callback, 1, NULL);
   done(source);
   done(callback);
   return 1;
}

#define GETTER(name, kind) static kind* CEF_CALLBACK get_##name(cef_client_t* self) { return &PAGE(self, client)->name; }

GETTER(render, cef_render_handler_t)
GETTER(life, cef_life_span_handler_t)
GETTER(display, cef_display_handler_t)
GETTER(load, cef_load_handler_t)
GETTER(request, cef_request_handler_t)
GETTER(menu, cef_context_menu_handler_t)
GETTER(permission, cef_permission_handler_t)
GETTER(download, cef_download_handler_t)
GETTER(dialog, cef_jsdialog_handler_t)

static void add_switch(cef_command_line_t* line, const char* name, const char* value) {
   cef_string_t wide_name = {0}, wide_value = {0};
   system_string(name, &wide_name);
   if (value == NULL) {
      line->append_switch(line, &wide_name);
   } else {
      system_string(value, &wide_value);
      line->append_switch_with_value(line, &wide_name, &wide_value);
      cef_string_clear(&wide_value);
   }
   cef_string_clear(&wide_name);
}

static void CEF_CALLBACK before_command_line(cef_app_t* self, const cef_string_t* type, cef_command_line_t* line) {
   if (type == NULL || type->length == 0) {
      static const char* const plain[] = {
         "disable-extensions", "disable-component-update", "disable-background-networking", "disable-sync", "disable-default-apps", "disable-spell-checking", "disable-print-preview",
         "disable-pdf-extension", "disable-breakpad", "no-first-run", "no-default-browser-check", "no-pings", "disable-chrome-login-prompt", "disable-session-crashed-bubble"
      };
      char extra[512];
      for (size_t i = 0; i < sizeof(plain) / sizeof(plain[0]); i++) {
         add_switch(line, plain[i], NULL);
      }
      add_switch(line, "autoplay-policy", "no-user-gesture-required");
      add_switch(line, "allow-browser-signin", "false");
      add_switch(line, "disk-cache-size", "104857600");
      add_switch(line, "js-flags", "--optimize-for-size");
      add_switch(
         line, "disable-features",
         "HardwareMediaKeyHandling,MediaSessionService,GlobalMediaControls,Translate,OptimizationHints,OptimizationGuideModelDownloading,MediaRouter,CalculateNativeWinOcclusion,"
         "SpareRendererForSitePerProcess,AutofillServerCommunication,InterestFeedContentSuggestions,BackForwardCache,CertificateTransparencyComponentUpdater,WebRtcHideLocalIpsWithMdns"
      );
#ifndef _WIN32
      add_switch(line, "ozone-platform", system_variable("DISPLAY", extra, sizeof(extra)) ? "x11" : "headless");
#endif
      if (system_variable("TITANIUM_SWITCHES", extra, sizeof(extra))) {
         char* rest = extra;
         while (*rest != 0) {
            char* end = strchr(rest, ' ');
            if (end != NULL) {
               *end = 0;
            }
            char* value = strchr(rest, '=');
            if (value != NULL) {
               *value++ = 0;
            }
            add_switch(line, rest, value);
            if (end == NULL) {
               break;
            }
            rest = end + 1;
         }
      }
   }
   done(line);
}

static void set_folder(cef_string_t* target, const char* folder, const char* name) {
   char text[2300];
#ifdef _WIN32
   snprintf(text, sizeof(text), name[0] == 0 ? "%s" : "%s\\%s", folder, name);
#else
   snprintf(text, sizeof(text), name[0] == 0 ? "%s" : "%s/%s", folder, name);
#endif
   system_string(text, target);
}

static cef_request_context_t* guest(void) {
   cef_request_context_settings_t settings = {0};
   settings.size = sizeof(settings);
   set_folder(&settings.cache_path, data_folder, "YouTube");
   cef_request_context_t* context = cef_request_context_create_context(&settings, NULL);
   cef_string_clear(&settings.cache_path);
   return context;
}

static void open_page(page_t* page) {
   cef_window_info_t window = {0};
   cef_browser_settings_t settings = {0};
   cef_string_t address = {0};
   page->wanted = 1;
   if (!ready || closing || page->browser != NULL || page->opening) {
      return;
   }
   window.size = sizeof(window);
   window.windowless_rendering_enabled = 1;
   window.runtime_style = CEF_RUNTIME_STYLE_ALLOY;
   settings.size = sizeof(settings);
   settings.windowless_frame_rate = page->rate;
   settings.background_color = page->number == DISCORD ? 0xFF313338 : 0xFF0F0F0F;
   system_string(homes[page->number], &address);
   page->opening = 1;
   if (!cef_browser_host_create_browser(&window, &page->client, &address, &settings, NULL, page->number == DISCORD ? NULL : guest())) {
      page->opening = 0;
      say(page->number, 'E', "The page cannot be opened");
   }
   cef_string_clear(&address);
}

static void close_page(page_t* page) {
   page->wanted = 0;
   if (page->browser != NULL || page->opening) {
      page->leaving = 1;
      if (page->host != NULL) {
         page->host->close_browser(page->host, 1);
      }
   } else {
      say(page->number, 'Z', "");
   }
}

static void CEF_CALLBACK context_ready(cef_browser_process_handler_t* self) {
   ready = 1;
   for (int i = 0; i < PAGES; i++) {
      if (pages[i].wanted) {
         open_page(&pages[i]);
      }
   }
}

static int CEF_CALLBACK started_again(cef_browser_process_handler_t* self, cef_command_line_t* line, const cef_string_t* folder) {
   done(line);
   return 1;
}

static cef_browser_process_handler_t process_handler = {.on_context_initialized = context_ready, .on_already_running_app_relaunch = started_again};

static cef_browser_process_handler_t* CEF_CALLBACK get_process_handler(cef_app_t* self) {
   return &process_handler;
}

static cef_app_t app = {.on_before_command_line_processing = before_command_line, .get_browser_process_handler = get_process_handler};

static void press_key(page_t* page, int type, int key, int modifiers, char16_t letter) {
   cef_key_event_t event = {0};
   event.size = sizeof(event);
   event.type = (cef_key_event_type_t)type;
   event.modifiers = (uint32_t)modifiers;
   event.windows_key_code = key;
   event.native_key_code = system_scan_code(type == KEYEVENT_CHAR ? 0 : key);
   event.character = letter;
   event.unmodified_character = letter;
   page->host->send_key_event(page->host, &event);
}

static void stroke(page_t* page, int key, int modifiers, char16_t letter) {
   press_key(page, KEYEVENT_RAWKEYDOWN, key, modifiers, letter);
   if (letter != 0 && (modifiers & (EVENTFLAG_CONTROL_DOWN | EVENTFLAG_ALT_DOWN)) == 0) {
      press_key(page, KEYEVENT_CHAR, letter, modifiers, letter);
   }
   press_key(page, KEYEVENT_KEYUP, key, modifiers, letter);
}

static void type_text(page_t* page, const char* text) {
   cef_string_t wide = {0};
   system_string(text, &wide);
   if (wide.length == 1) {
      int shift = 0, key = system_key_of(wide.str[0], &shift);
      stroke(page, key, shift ? EVENTFLAG_SHIFT_DOWN : 0, wide.str[0]);
   } else if (wide.length > 1) {
      cef_range_t everywhere = {UINT32_MAX, UINT32_MAX};
      page->host->ime_commit_text(page->host, &wide, &everywhere, 0);
   }
   cef_string_clear(&wide);
}

static void edit(page_t* page, const char* name) {
   cef_frame_t* frame = page->browser->get_focused_frame(page->browser);
   if (frame == NULL) {
      frame = page->browser->get_main_frame(page->browser);
   }
   if (frame == NULL) {
      return;
   }
   if ((strcmp(name, "copy") == 0 || strcmp(name, "cut") == 0) && page->chosen.length > 0) {
      say(page->number, 'X', page->chosen.str);
   }
   if (strcmp(name, "copy") == 0) {
      frame->copy(frame);
   } else if (strcmp(name, "cut") == 0) {
      frame->cut(frame);
   } else if (strcmp(name, "paste") == 0) {
      frame->paste(frame);
   } else if (strcmp(name, "undo") == 0) {
      frame->undo(frame);
   } else if (strcmp(name, "redo") == 0) {
      frame->redo(frame);
   } else if (strcmp(name, "all") == 0) {
      frame->select_all(frame);
   }
   done(frame);
}

static void press_mouse(page_t* page, int x, int y, int button, int down, int clicks, int modifiers) {
   static const int flags[] = {EVENTFLAG_LEFT_MOUSE_BUTTON, EVENTFLAG_MIDDLE_MOUSE_BUTTON, EVENTFLAG_RIGHT_MOUSE_BUTTON};
   static const cef_mouse_button_type_t types[] = {MBT_LEFT, MBT_MIDDLE, MBT_RIGHT};
   cef_browser_host_t* host = page->host;
   if (button < 0 || button > 2) {
      return;
   }
   if (page->dragged != NULL && button == LEFT_BUTTON && !down) {
      page->buttons &= ~flags[button];
      cef_mouse_event_t event = mouse(page, x, y, modifiers);
      if (page->drag_wanted != DRAG_OPERATION_NONE) {
         host->drag_target_drop(host, &event);
      } else {
         host->drag_target_drag_leave(host);
      }
      host->drag_source_ended_at(host, x, y, page->drag_wanted);
      host->drag_source_system_drag_ended(host);
      done(page->dragged);
      page->dragged = NULL;
      return;
   }
   if (down) {
      page->buttons |= flags[button];
   }
   cef_mouse_event_t event = mouse(page, x, y, modifiers);
   if (!down) {
      page->buttons &= ~flags[button];
   }
   host->send_mouse_click_event(host, &event, types[button], !down, clicks);
}

static void move_mouse(page_t* page, int x, int y, int modifiers) {
   cef_mouse_event_t event = mouse(page, x, y, modifiers);
   if (page->dragged != NULL) {
      page->host->drag_target_drag_over(page->host, &event, page->drag_allowed);
   } else {
      page->host->send_mouse_move_event(page->host, &event, 0);
   }
}

static void go_home(page_t* page) {
   cef_frame_t* frame = page->browser->get_main_frame(page->browser);
   cef_string_t address = {0};
   system_string(homes[page->number], &address);
   if (frame != NULL) {
      frame->load_url(frame, &address);
      done(frame);
   }
   cef_string_clear(&address);
}

static void run_script(page_t* page, const char* text) {
   cef_frame_t* frame = page->browser->get_main_frame(page->browser);
   cef_string_t code = {0}, name = {0};
   system_string(text, &code);
   if (frame != NULL) {
      frame->execute_java_script(frame, &code, &name, 0);
      done(frame);
   }
   cef_string_clear(&code);
}

static void CEF_CALLBACK watch_whole(cef_task_t* self) {
   page_t* page = PAGE(self, watch);
   if (page->host != NULL && !page->whole && page->visible == 2) {
      stroke(page, 'F', 0, 'f');
   }
}

static void fill_page(page_t* page, int whole) {
   if (whole == page->whole) {
      say(page->number, 'F', whole ? "1" : "0");
   } else if (whole) {
      run_script(page, "document.activeElement&&document.activeElement.blur()");
      page->host->set_focus(page->host, 1);
      cef_post_delayed_task(TID_UI, &page->watch, SETTLE);
   } else {
      page->host->exit_fullscreen(page->host, 1);
   }
}

static void quit(void) {
   if (closing) {
      return;
   }
   closing = 1;
   if (is_empty()) {
      cef_quit_message_loop();
      return;
   }
   for (int i = 0; i < PAGES; i++) {
      if (pages[i].host != NULL) {
         pages[i].host->close_browser(pages[i].host, 1);
      }
   }
}

static void obey(const char* text) {
   int a = 0, b = 0, c = 0, d = 0, e = 0, f = 0;
   char content[8192];
   if (text[0] == 'Q') {
      quit();
      return;
   }
   if (text[0] == 0 || text[1] < '0' || text[1] >= '0' + PAGES) {
      return;
   }
   page_t* page = &pages[text[1] - '0'];
   const char* rest = text[2] == ' ' ? text + 3 : text + 2;
   switch (text[0]) {
      case 'N':
         page->leaving = page->browser != NULL || page->opening ? page->leaving : 0;
         open_page(page);
         return;
      case 'Z':
         close_page(page);
         return;
      case 'O':
         voice = rest[0] == '1';
         return;
      case 'G':
         page->rate = atoi(rest) < 1 ? 1 : atoi(rest) > RATE ? RATE : atoi(rest);
         if (page->host != NULL) {
            page->host->set_windowless_frame_rate(page->host, page->rate);
         }
         return;
      case 'V':
         page->visible = rest[0] == '1' ? 1 : rest[0] == '2' ? 2 : 0;
         if (page->host != NULL) {
            show(page);
            if (page->visible) {
               page->host->invalidate(page->host, PET_VIEW);
            }
         }
         return;
      case 'S':
         if (sscanf(rest, "%d %d %d", &a, &b, &c) == 3) {
            page->width = a < 16 ? 16 : a;
            page->height = b < 16 ? 16 : b;
            page->scale = c < 250 ? 0.25 : c / 1000.0;
            if (page->host != NULL) {
               page->host->notify_screen_info_changed(page->host);
               page->host->was_resized(page->host);
            }
         }
         return;
      default:
         break;
   }
   if (page->host == NULL || closing || page->leaving) {
      return;
   }
   switch (text[0]) {
      case 'M':
         if (sscanf(rest, "%d %d %d", &a, &b, &c) == 3) {
            move_mouse(page, a, b, c);
         }
         break;
      case 'B':
         if (sscanf(rest, "%d %d %d %d %d %d", &a, &b, &c, &d, &e, &f) == 6) {
            press_mouse(page, a, b, c, d, e, f);
         }
         break;
      case 'W':
         if (sscanf(rest, "%d %d %d %d %d", &a, &b, &c, &d, &e) == 5) {
            cef_mouse_event_t event = mouse(page, a, b, e);
            page->host->send_mouse_wheel_event(page->host, &event, c, d);
         }
         break;
      case 'K':
         if (sscanf(rest, "%d %d %d", &a, &b, &c) == 3) {
            stroke(page, a, b, (char16_t)c);
         }
         break;
      case 'T':
         unpack(rest, content, sizeof(content));
         type_text(page, content);
         break;
      case 'D':
         edit(page, rest);
         break;
      case 'H':
         go_home(page);
         break;
      case 'F':
         if (page->number == YOUTUBE) {
            fill_page(page, rest[0] == '1');
         }
         break;
      case 'I':
         if (page->number == YOUTUBE) {
            run_script(page, "(()=>{const v=document.querySelector('video');console.log('" ANSWER "'+(!v?0:v.paused||v.ended?1:2))})()");
         }
         break;
      case 'P':
         if (page->number == YOUTUBE) {
            run_script(page, "(()=>{const v=document.querySelector('video');if(v){v.paused?v.play():v.pause()}})()");
         }
         break;
      default:
         break;
   }
}

static void CEF_CALLBACK run_lines(cef_task_t* self) {
   while (1) {
      system_lock();
      line_t* line = first_line;
      if (line != NULL) {
         first_line = line->next;
         if (first_line == NULL) {
            last_line = NULL;
         }
      }
      system_unlock();
      if (line == NULL) {
         return;
      }
      obey(line->text);
      free(line);
   }
}

static cef_task_t lines_task = {.execute = run_lines};

static void add_line(const char* text, size_t length) {
   line_t* line = malloc(sizeof(line_t) + length + 1);
   if (line == NULL) {
      return;
   }
   memcpy(line->text, text, length);
   line->text[length] = 0;
   line->next = NULL;
   system_lock();
   if (last_line == NULL) {
      first_line = line;
   } else {
      last_line->next = line;
   }
   last_line = line;
   system_unlock();
   cef_post_task(TID_UI, &lines_task);
}

static void hear(void) {
   static char buffer[65536];
   size_t filled = 0;
   while (1) {
      int count = system_read(buffer + filled, (int)(sizeof(buffer) - filled));
      if (count <= 0) {
         break;
      }
      filled += (size_t)count;
      size_t start = 0;
      for (size_t i = 0; i < filled; i++) {
         if (buffer[i] == '\n') {
            add_line(buffer + start, i - start);
            start = i + 1;
         }
      }
      memmove(buffer, buffer + start, filled - start);
      filled -= start;
      if (filled == sizeof(buffer)) {
         filled = 0;
      }
   }
   add_line("Q", 1);
   system_leave_later(10000);
}

static void prepare(page_t* page, int number) {
   page->number = number;
   page->width = 1280;
   page->height = 800;
   page->scale = 1.0;
   page->rate = RATE;
   page->pointer = -1;
   base(&page->client, sizeof(page->client));
   base(&page->render, sizeof(page->render));
   base(&page->life, sizeof(page->life));
   base(&page->display, sizeof(page->display));
   base(&page->load, sizeof(page->load));
   base(&page->request, sizeof(page->request));
   base(&page->menu, sizeof(page->menu));
   base(&page->permission, sizeof(page->permission));
   base(&page->download, sizeof(page->download));
   base(&page->dialog, sizeof(page->dialog));
   base(&page->watch, sizeof(page->watch));
   page->client.get_render_handler = get_render;
   page->client.get_life_span_handler = get_life;
   page->client.get_display_handler = get_display;
   page->client.get_load_handler = get_load;
   page->client.get_request_handler = get_request;
   page->client.get_context_menu_handler = get_menu;
   page->client.get_permission_handler = get_permission;
   page->client.get_download_handler = get_download;
   page->client.get_jsdialog_handler = get_dialog;
   page->render.get_view_rect = view_rect;
   page->render.get_screen_info = screen_info;
   page->render.get_screen_point = screen_point;
   page->render.on_popup_show = popup_show;
   page->render.on_popup_size = popup_size;
   page->render.on_paint = paint;
   page->render.start_dragging = start_dragging;
   page->render.update_drag_cursor = drag_cursor;
   page->render.on_text_selection_changed = selection_changed;
   page->life.on_before_popup = before_popup;
   page->life.on_after_created = after_created;
   page->life.do_close = do_close;
   page->life.on_before_close = before_close;
   page->display.on_address_change = address_change;
   page->display.on_title_change = title_change;
   page->display.on_fullscreen_mode_change = whole_change;
   page->display.on_cursor_change = cursor_change;
   page->display.on_console_message = console_message;
   page->load.on_load_start = load_start;
   page->load.on_load_end = load_end;
   page->load.on_load_error = load_error;
   page->request.on_before_browse = before_browse;
   page->request.on_open_urlfrom_tab = open_from_tab;
   page->request.on_render_process_terminated = page_ended;
   page->menu.on_before_context_menu = before_menu;
   page->permission.on_request_media_access_permission = media_request;
   page->permission.on_show_permission_prompt = permission_prompt;
   page->download.can_download = can_download;
   page->download.on_before_download = before_download;
   page->download.on_download_updated = download_updated;
   page->dialog.on_jsdialog = js_dialog;
   page->dialog.on_before_unload_dialog = leave_dialog;
   page->watch.execute = watch_whole;
}

static int run_host(cef_main_args_t* arguments) {
   char program[2048], text[256];
   cef_settings_t settings = {0};
   system_program(program, sizeof(program));
   char* cut = strrchr(program, '/');
   char* other = strrchr(program, '\\');
   char folder[2048];
   cut = other > cut ? other : cut;
   snprintf(folder, sizeof(folder), "%.*s", cut == NULL ? 0 : (int)(cut - program), program);
   if (
      !system_variable("TITANIUM_HOME", homes[DISCORD], sizeof(homes[DISCORD])) || !system_variable("TITANIUM_VIDEOS", homes[YOUTUBE], sizeof(homes[YOUTUBE]))
      || !system_variable("TITANIUM_DATA", data_folder, sizeof(data_folder)) || !system_variable("TITANIUM_FRAMES", frames_folder, sizeof(frames_folder))
   ) {
      say(DISCORD, 'E', "The start information is missing");
      return 3;
   }
   voice = system_variable("TITANIUM_VOICE", text, sizeof(text)) && text[0] == '1';
   for (int i = 0; i < PAGES; i++) {
      prepare(&pages[i], i);
      host_of(homes[i], home_hosts[i], sizeof(home_hosts[i]));
   }
   base(&app, sizeof(app));
   base(&process_handler, sizeof(process_handler));
   base(&lines_task, sizeof(lines_task));
   settings.size = sizeof(settings);
   settings.no_sandbox = 1;
   settings.windowless_rendering_enabled = 1;
   settings.command_line_args_disabled = 1;
   settings.persist_session_cookies = 1;
   settings.disable_signal_handlers = 1;
   settings.background_color = 0xFF313338;
   settings.log_severity = LOGSEVERITY_DISABLE;
   system_string(program, &settings.browser_subprocess_path);
   set_folder(&settings.resources_dir_path, folder, "");
   set_folder(&settings.locales_dir_path, folder, "locales");
   set_folder(&settings.root_cache_path, data_folder, "");
   set_folder(&settings.cache_path, data_folder, "Default");
   system_string("en-US", &settings.locale);
   if (system_variable("TITANIUM_LOG", text, sizeof(text))) {
      settings.log_severity = LOGSEVERITY_WARNING;
      system_string(text, &settings.log_file);
   }
   if (!cef_initialize(arguments, &settings, &app, NULL)) {
      int code = cef_get_exit_code();
      say(DISCORD, 'E', code == CEF_RESULT_CODE_NORMAL_EXIT_PROCESS_NOTIFIED ? "Already open in another Minecraft" : "Chromium cannot start");
      return code == 0 ? 4 : code;
   }
   system_start(hear);
   cef_run_message_loop();
   for (int i = 0; i < PAGES; i++) {
      system_unshare(&pages[i].shared);
   }
   cef_shutdown();
   return 0;
}

int titanium_main(int argc, char** argv) {
   cef_main_args_t arguments = {0};
   system_arguments(&arguments, argc, argv);
   const char* hash = cef_api_hash(CEF_API_VERSION, 0);
   if (hash == NULL || strcmp(hash, CEF_API_HASH_PLATFORM) != 0) {
      system_write("E0 77726f6e67204368726f6d69756d2076657273696f6e\n", 48);
      return 2;
   }
   if (system_is_child(argc, argv)) {
      return cef_execute_process(&arguments, NULL, NULL);
   }
   return run_host(&arguments);
}
