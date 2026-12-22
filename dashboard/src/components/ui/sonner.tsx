import { Toaster as Sonner, type ToasterProps } from "sonner";

export function Toaster(props: ToasterProps) {
  return (
    <Sonner
      position="top-right"
      closeButton
      richColors
      toastOptions={{
        classNames: {
          toast: "rounded-xl border border-border font-sans text-sm shadow-lg",
        },
      }}
      {...props}
    />
  );
}

export { toast } from "sonner";
