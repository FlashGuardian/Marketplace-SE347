import apiClient from './apiClient';

export interface ProductImage {
  id: number;
  url: string;
  sortOrder: number;
  thumbnail: boolean;
}

export interface ProductDetail {
  id: number;
  name: string;
  description: string;
  price: number;
  conditionLevel: string;
  pickupLocation: string | null;
  status: 'SELLING' | 'HELD';
  createdAt: string;
  category: { id: number; name: string };
  seller: { id: number; fullName: string };
  images: ProductImage[];
}

export interface CreateProductInput {
  name: string;
  description: string;
  price: number;
  categoryId: number;
  conditionLevel: string;
  pickupLocation?: string;
  images: File[]; // ảnh đầu tiên là ảnh đại diện
}

export interface CreatedProduct {
  id: number;
  status: string;
  imageUrls: string[];
}

// UC05 xem chi tiết (công khai) và UC06 đăng bán (cần đăng nhập, multipart/form-data).
export const productService = {
  detail: async (id: number): Promise<ProductDetail> => (await apiClient.get<ProductDetail>(`/products/${id}`)).data,

  create: async (input: CreateProductInput): Promise<CreatedProduct> => {
    const form = new FormData();
    form.append('name', input.name);
    form.append('description', input.description);
    form.append('price', String(input.price));
    form.append('categoryId', String(input.categoryId));
    form.append('conditionLevel', input.conditionLevel);
    if (input.pickupLocation) form.append('pickupLocation', input.pickupLocation);
    form.append('thumbnailIndex', '0');
    input.images.forEach((file) => form.append('images', file));
    return (await apiClient.post<CreatedProduct>('/products', form, { timeout: 60000 })).data;
  },
};

export type ProductStatus = 'SELLING' | 'HELD' | 'SOLD' | 'HIDDEN' | 'REMOVED';

// UC08: một dòng trong "Sản phẩm của tôi"; các cờ can* do backend tính theo BR-01 và BR-08.
export interface MyProductItem {
  id: number;
  name: string;
  price: number;
  status: ProductStatus;
  hiddenBy: 'SELLER' | 'ADMIN' | 'SYSTEM' | null;
  violationReason: string | null;
  conditionLevel: string;
  categoryName: string;
  thumbnailUrl: string | null;
  createdAt: string;
  editedAt: string | null;
  hasActiveOrder: boolean;
  canEdit: boolean;
  canHide: boolean;
  canShow: boolean;
}

// UC07: dữ liệu mở form chỉnh sửa; coreLocked = true khi sản phẩm đang có đơn (BR-08).
export interface MyProductDetail {
  id: number;
  name: string;
  description: string;
  price: number;
  conditionLevel: string;
  pickupLocation: string | null;
  status: ProductStatus;
  hiddenBy: 'SELLER' | 'ADMIN' | 'SYSTEM' | null;
  violationReason: string | null;
  coreLocked: boolean;
  category: { id: number; name: string };
  images: ProductImage[];
}

export interface UpdateProductInput {
  name: string;
  description: string;
  price: number;
  categoryId: number;
  conditionLevel: string;
  pickupLocation?: string;
  removeImageIds: number[];
  newImages: File[];
}

export const myProductService = {
  list: async (status?: ProductStatus): Promise<MyProductItem[]> =>
    (await apiClient.get<MyProductItem[]>('/my/products', { params: status ? { status } : {} })).data,

  detail: async (id: number): Promise<MyProductDetail> => (await apiClient.get<MyProductDetail>(`/my/products/${id}`)).data,

  update: async (id: number, input: UpdateProductInput): Promise<MyProductDetail> => {
    const form = new FormData();
    form.append('name', input.name);
    form.append('description', input.description);
    form.append('price', String(input.price));
    form.append('categoryId', String(input.categoryId));
    form.append('conditionLevel', input.conditionLevel);
    form.append('pickupLocation', input.pickupLocation ?? '');
    input.removeImageIds.forEach((imageId) => form.append('removeImageIds', String(imageId)));
    input.newImages.forEach((file) => form.append('images', file));
    return (await apiClient.post<MyProductDetail>(`/my/products/${id}`, form, { timeout: 60000 })).data;
  },

  hide: async (id: number): Promise<MyProductItem> => (await apiClient.post<MyProductItem>(`/my/products/${id}/hide`)).data,

  show: async (id: number): Promise<MyProductItem> => (await apiClient.post<MyProductItem>(`/my/products/${id}/show`)).data,
};

// Lấy thông báo lỗi {code, message} do backend trả về.
export function apiErrorMessage(error: unknown, fallback: string): string {
  const data = (error as { response?: { data?: { message?: string } } })?.response?.data;
  return data?.message ?? fallback;
}
