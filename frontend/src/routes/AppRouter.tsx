import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import MainLayout from '../layouts/MainLayout';
import AdminLayout from '../layouts/AdminLayout';
import ProtectedRoute from './ProtectedRoute';
import AdminRoute from './AdminRoute';
import HomePage from '../pages/public/HomePage';
import SearchPage from '../pages/public/SearchPage';
import ProductDetailPage from '../pages/public/ProductDetailPage';
import LoginPage from '../pages/auth/LoginPage';
import RegisterPage from '../pages/auth/RegisterPage';
import UserPage from '../pages/user/UserPage';
import ProfilePage from '../pages/user/ProfilePage';
import MyOrdersPage from '../pages/user/MyOrdersPage';
import AdminPage from '../pages/admin/AdminPage';
import AdminCategoriesPage from '../pages/admin/AdminCategoriesPage';
import AdminAuditLogsPage from '../pages/admin/AdminAuditLogsPage';
import AdminReportsPage from '../pages/admin/AdminReportsPage';
import AdminRelatedOrderPage from '../pages/admin/AdminRelatedOrderPage';
import ForbiddenPage from '../pages/errors/ForbiddenPage';
import NotFoundPage from '../pages/errors/NotFoundPage';
import CartPage from '../pages/cart/CartPage';
import NotificationsPage from '../pages/notification/NotificationsPage';
import CheckoutPage from '../pages/order/CheckoutPage';
import MyOrdersPage from '../pages/order/MyOrdersPage';
import OrderDetailPage from '../pages/order/OrderDetailPage';
import SellPage from '../pages/seller/SellPage';
import MyProductsPage from '../pages/seller/MyProductsPage';
import EditProductPage from '../pages/seller/EditProductPage';
import AdminProductsPage from '../pages/admin/AdminProductsPage';

export default function AppRouter() { return <BrowserRouter><Routes>
  <Route element={<MainLayout />}>
    <Route index element={<HomePage />} /><Route path="search" element={<SearchPage />} /><Route path="products/:productId" element={<ProductDetailPage />} />
    <Route path="login" element={<LoginPage />} /><Route path="register" element={<RegisterPage />} />
    <Route element={<ProtectedRoute allowedRoles={['USER']} />}>

      <Route path="cart" element={<CartPage />} /><Route path="checkout" element={<CheckoutPage />} /><Route path="sell" element={<SellPage />} /><Route path="my-products" element={<MyProductsPage />} /><Route path="my-products/:productId/edit" element={<EditProductPage />} /><Route path="my-orders" element={<MyOrdersPage />} /><Route path="my-orders/purchases/:purchaseId" element={<OrderDetailPage />} /><Route path="my-orders/parts/:partId" element={<OrderDetailPage />} /><Route path="chat" element={<UserPage />} /><Route path="notifications" element={<NotificationsPage />} /><Route path="profile" element={<ProfilePage />} /><Route path="change-password" element={<UserPage />} />

      <Route path="cart" element={<CartPage />} /><Route path="checkout" element={<UserPage />} /><Route path="sell" element={<SellPage />} /><Route path="my-products" element={<MyProductsPage />} /><Route path="my-products/:productId/edit" element={<EditProductPage />} /><Route path="my-orders" element={<MyOrdersPage />} /><Route path="chat" element={<UserPage />} /><Route path="notifications" element={<NotificationsPage />} /><Route path="profile" element={<ProfilePage />} /><Route path="change-password" element={<UserPage />} />

    </Route>
    <Route path="403" element={<ForbiddenPage />} />
  </Route>
  <Route element={<AdminRoute />}><Route path="admin" element={<AdminLayout />}>
    <Route index element={<Navigate to="statistics" replace />} /><Route path="dashboard" element={<Navigate to="statistics" replace />} /><Route path="accounts" element={<AdminPage />} /><Route path="categories" element={<AdminCategoriesPage />} /><Route path="audit-logs" element={<AdminAuditLogsPage />} /><Route path="products" element={<AdminProductsPage />} /><Route path="reports" element={<AdminReportsPage />} /><Route path="statistics" element={<AdminPage />} /><Route path="reports/:reportId/orders/:orderId" element={<AdminRelatedOrderPage />} />
  </Route></Route>
  <Route path="*" element={<NotFoundPage />} />
</Routes></BrowserRouter>; }
