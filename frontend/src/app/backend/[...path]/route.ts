import { NextRequest } from "next/server";

export const runtime = "nodejs";

type RouteContext = {
  params: Promise<{ path: string[] }>;
};

const BACKEND_API_URL = process.env.BACKEND_API_URL ?? "http://localhost:8080";
const REQUEST_HOP_HEADERS = ["connection", "content-length", "host", "transfer-encoding"];
const RESPONSE_HOP_HEADERS = ["connection", "content-encoding", "content-length", "transfer-encoding"];

async function proxy(request: NextRequest, context: RouteContext): Promise<Response> {
  try {
    const { path } = await context.params;
    const target = new URL(`/${path.map(encodeURIComponent).join("/")}${request.nextUrl.search}`, BACKEND_API_URL);
    const headers = new Headers(request.headers);
    REQUEST_HOP_HEADERS.forEach((name) => headers.delete(name));

    const body = request.method === "GET" || request.method === "HEAD"
      ? undefined
      : await request.arrayBuffer();
    const backendResponse = await fetch(target, {
      method: request.method,
      headers,
      body,
      cache: "no-store",
      redirect: "manual",
    });
    const responseHeaders = new Headers(backendResponse.headers);
    RESPONSE_HOP_HEADERS.forEach((name) => responseHeaders.delete(name));

    return new Response(request.method === "HEAD" ? null : backendResponse.body, {
      status: backendResponse.status,
      statusText: backendResponse.statusText,
      headers: responseHeaders,
    });
  } catch {
    return Response.json({
      status: 502,
      title: "Backend no disponible",
      detail: "No se pudo conectar con el servicio Radar Fiscal.",
    }, { status: 502 });
  }
}

export const GET = proxy;
export const HEAD = proxy;
export const POST = proxy;
export const PUT = proxy;
export const PATCH = proxy;
export const DELETE = proxy;