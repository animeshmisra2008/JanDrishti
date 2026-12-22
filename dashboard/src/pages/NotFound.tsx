import { Link } from "react-router-dom";
import { Compass } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";

export default function NotFoundPage() {
  return (
    <div className="flex min-h-screen items-center justify-center px-4 py-10">
      <Card className="w-full max-w-md p-8 text-center">
        <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-navy-50 text-navy-700">
          <Compass className="h-7 w-7" aria-hidden="true" />
        </div>
        <p className="text-xs font-semibold uppercase tracking-[0.14em] text-orange-600">404</p>
        <h1 className="mt-1 text-xl font-bold text-navy-900">Page not found</h1>
        <p className="mt-2 text-sm text-muted-foreground">
          The page you were looking for does not exist or has moved.
        </p>
        <Button asChild className="mt-6">
          <Link to="/queue">Back to the report queue</Link>
        </Button>
      </Card>
    </div>
  );
}
