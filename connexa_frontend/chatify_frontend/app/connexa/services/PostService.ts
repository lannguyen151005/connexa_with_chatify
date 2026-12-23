
import api from "@/app/utils/api";
import { CreatePostPayload } from "../types/Post";

export async function uploadPostFile(file: File): Promise<string> {
  const formData = new FormData();
  formData.append("file", file);

  const response = await api.post("/api/upload", formData, {
    timeout: 180000,
  });

  const url = response.data?.url;

  if (!url) {
    throw new Error("Backend không trả về URL file.");
  }

  return url;
}

export async function createPost(payload: CreatePostPayload) {
  const response = await api.post("/api/v1/posts", payload);
  const result = response.data;

  if (result?.success === false) {
    throw new Error(result.message || "Đăng bài thất bại.");
  }

  return result?.data ?? result;
}

type ApiError = { response?: { data?: { code?: string; category?: string; message?: string; data?: { code?: string; category?: string; message?: string } } }; message?: string };

export function isContentPolicyViolation(error: unknown): boolean {
  const value = error as ApiError;
  return value?.response?.data?.code === "CONTENT_POLICY_VIOLATION"
    || value?.response?.data?.data?.code === "CONTENT_POLICY_VIOLATION";
}

export function getContentPolicyCategory(error: unknown): string | null {
  const value = error as ApiError;
  return value?.response?.data?.data?.category
    ?? value?.response?.data?.category
    ?? null;
}

export function getApiErrorMessage(error: unknown, fallback: string): string {
  const value = error as ApiError;
  return value?.response?.data?.message
    ?? value?.response?.data?.data?.message
    ?? value?.message
    ?? fallback;
}
