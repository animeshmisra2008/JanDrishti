import { useState } from "react";
import { ImageOff } from "lucide-react";
import { resolveMediaUrl } from "@/lib/api";
import { cn } from "@/lib/utils";

interface MediaImageProps {
  src: string | null | undefined;
  alt: string;
  className?: string;
  /** Wrapper classes (sizing / rounding / overflow). */
  wrapperClassName?: string;
  loading?: "lazy" | "eager";
}

/** Renders an API media URL resolved against the API origin, with a graceful fallback. */
export function MediaImage({ src, alt, className, wrapperClassName, loading = "lazy" }: MediaImageProps) {
  const [failed, setFailed] = useState(false);
  const resolved = resolveMediaUrl(src);

  if (!resolved || failed) {
    return (
      <div
        className={cn(
          "flex items-center justify-center bg-navy-50 text-muted-foreground",
          wrapperClassName,
          className,
        )}
        role="img"
        aria-label={`${alt} (image unavailable)`}
      >
        <ImageOff className="h-6 w-6" aria-hidden="true" />
      </div>
    );
  }

  return (
    <div className={cn("overflow-hidden bg-navy-50", wrapperClassName)}>
      <img
        src={resolved}
        alt={alt}
        loading={loading}
        decoding="async"
        onError={() => setFailed(true)}
        className={cn("h-full w-full object-cover", className)}
      />
    </div>
  );
}
