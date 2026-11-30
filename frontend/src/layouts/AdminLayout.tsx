import { Outlet, ScrollRestoration } from "react-router";
import AdminSidebar from "../components/AdminSidebar";

export default function AdminLayout() {
  return (
    <div className="min-h-screen flex flex-col md:flex-row">
      <AdminSidebar />
      <Outlet />
      <ScrollRestoration />
    </div>
  );
}
