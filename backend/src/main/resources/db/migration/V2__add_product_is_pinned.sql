-- Cot nay co trong schema.prisma nhung bi thieu trong migration goc cua Prisma.
ALTER TABLE "products" ADD COLUMN IF NOT EXISTS "is_pinned" BOOLEAN NOT NULL DEFAULT false;
