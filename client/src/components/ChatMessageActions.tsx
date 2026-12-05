import { Check, MoreHorizontal, ListChecks, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";

export function ChatMessageActions({
  selecting, selected, alignRight, disabled, onSelect, onDelete,
}: {
  selecting: boolean;
  selected: boolean;
  alignRight: boolean;
  disabled: boolean;
  onSelect: () => void;
  onDelete: () => void;
}) {
  const control = "inline-flex size-11 shrink-0 items-center justify-center rounded-lg text-muted-foreground hover:bg-muted/75 hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:opacity-45 sm:size-9";
  if (selecting) {
    return (
      <button type="button" role="checkbox" aria-label="选择这条消息" aria-checked={selected}
        disabled={disabled} onClick={onSelect} className={control}>
        <span className={"flex size-4 items-center justify-center rounded border " + (selected ? "border-primary bg-primary text-primary-foreground" : "border-muted-foreground/60")}>
          {selected && <Check className="size-3" aria-hidden="true" />}
        </span>
      </button>
    );
  }
  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <button type="button" aria-label="消息操作" title="消息操作" disabled={disabled} className={control}>
          <MoreHorizontal className="size-4" aria-hidden="true" />
        </button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align={alignRight ? "end" : "start"} className="min-w-36">
        <DropdownMenuItem onSelect={onSelect}>
          <ListChecks className="size-4" aria-hidden="true" />多选消息
        </DropdownMenuItem>
        <DropdownMenuItem onSelect={onDelete} className="text-destructive focus:text-destructive">
          <Trash2 className="size-4" aria-hidden="true" />删除这条消息
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

export function ChatMessageDeletionDialog({
  open, count, includesSceneReply, submitting, error, onCancel, onConfirm,
}: {
  open: boolean;
  count: number;
  includesSceneReply: boolean;
  submitting: boolean;
  error: string;
  onCancel: () => void;
  onConfirm: () => void;
}) {
  return (
    <AlertDialog open={open} onOpenChange={next => { if (!next && !submitting) onCancel(); }}>
      {open && <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>
            {count === 0 ? "消息已不在当前列表" : count === 1 ? "删除这条消息？" : "删除选中的 " + count + " 条消息？"}
          </AlertDialogTitle>
          <AlertDialogDescription>
            {count
              ? "所选消息将从聊天记录和下一次模型上下文中移除。引用这些消息的自动记忆也会退出上下文，你手动保存的记忆会保留。"
              : "请关闭此窗口后重新选择消息。"}
            {count > 0 && includesSceneReply && (
              <>{" "}场景里按段显示的整条回复，包括各人物的台词和旁白，会一起删除。</>
            )}
          </AlertDialogDescription>
        </AlertDialogHeader>
        {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
        <AlertDialogFooter>
          <AlertDialogCancel disabled={submitting}>取消</AlertDialogCancel>
          <Button type="button" variant="destructive" disabled={!count || submitting} onClick={onConfirm}>
            {submitting ? "正在删除…" : "确认删除"}
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>}
    </AlertDialog>
  );
}
