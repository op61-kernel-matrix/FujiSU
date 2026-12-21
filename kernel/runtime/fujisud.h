#ifndef __KSU_H_KSUD
#define __KSU_H_KSUD

#include <asm/syscall.h>

#define FUJISUD_PATH "/data/adb/fujisud"

void ksu_fujisud_init();
void ksu_fujisud_exit();

void ksu_execve_hook_fujisud(const struct pt_regs *regs);
void ksu_execveat_hook_fujisud(const struct pt_regs *regs);
void ksu_stop_input_hook_runtime(void);

#endif
