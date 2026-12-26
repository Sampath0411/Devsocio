import 'dart:convert';
import 'dart:typed_data';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:http/http.dart' as http;

import '../core/env.dart';

/// Image upload via Cloudinary unsigned upload — the same backend the web app
/// uses (`VITE_CLOUDINARY_*`). Returns an `https://` URL stored in the regular
/// `avatar` / `imageUrl` fields, so documents never embed base64 blobs and the
/// web client (which only accepts https image URLs) can render them.
///
/// Configure at build time:
///   --dart-define=CLOUDINARY_CLOUD=your-cloud-name
///   --dart-define=CLOUDINARY_PRESET=your-unsigned-preset
class UploadClient {
  bool get enabled => Env.cloudinaryEnabled;

  /// Hard upload cap (Cloudinary free tier is 10 MB; keep mobile tighter).
  static const int maxBytes = 5 * 1024 * 1024;

  /// Sniff the real image type from magic bytes — never trust the extension.
  static String? _sniffMime(Uint8List b) {
    if (b.length >= 3 && b[0] == 0xFF && b[1] == 0xD8 && b[2] == 0xFF) {
      return 'image/jpeg';
    }
    if (b.length >= 8 &&
        b[0] == 0x89 &&
        b[1] == 0x50 &&
        b[2] == 0x4E &&
        b[3] == 0x47 &&
        b[4] == 0x0D &&
        b[5] == 0x0A &&
        b[6] == 0x1A &&
        b[7] == 0x0A) {
      return 'image/png';
    }
    if (b.length >= 6) {
      final head = String.fromCharCodes(b.sublist(0, 6));
      if (head == 'GIF87a' || head == 'GIF89a') return 'image/gif';
    }
    if (b.length >= 12 &&
        String.fromCharCodes(b.sublist(0, 4)) == 'RIFF' &&
        String.fromCharCodes(b.sublist(8, 12)) == 'WEBP') {
      return 'image/webp';
    }
    return null;
  }

  Future<String> uploadBytes(Uint8List bytes, String filename) async {
    if (!enabled) {
      throw Exception('Image uploads are not configured — paste an image URL.');
    }
    if (bytes.isEmpty) throw Exception('Empty image.');
    if (bytes.length > maxBytes) {
      throw Exception('Image is too large (max 5 MB). Pick a smaller photo.');
    }
    final mime = _sniffMime(bytes);
    if (mime == null) {
      throw Exception('Unsupported image type. Use JPEG, PNG, WebP or GIF.');
    }
    final ext = switch (mime) {
      'image/jpeg' => 'jpg',
      'image/png' => 'png',
      'image/gif' => 'gif',
      'image/webp' => 'webp',
      _ => 'jpg',
    };
    final safeName = 'upload.$ext';
    final uri = Uri.parse(
        'https://api.cloudinary.com/v1_1/${Env.cloudinaryCloud}/image/upload');
    late http.Response res;
    try {
      final req = http.MultipartRequest('POST', uri)
        ..fields['upload_preset'] = Env.cloudinaryPreset
        ..files.add(http.MultipartFile.fromBytes('file', bytes,
            filename: safeName));
      final streamed = await req.send().timeout(const Duration(seconds: 30));
      res = await http.Response.fromStream(streamed);
    } catch (_) {
      throw Exception('Upload failed — check your connection and try again.');
    }
    Map<String, dynamic>? json;
    try {
      final decoded = jsonDecode(res.body);
      if (decoded is Map<String, dynamic>) json = decoded;
    } catch (_) {
      // ignore
    }
    if (res.statusCode < 200 || res.statusCode >= 300) {
      final msg = json?['error']?['message'];
      throw Exception(
          msg is String && msg.isNotEmpty ? msg : 'Upload failed (${res.statusCode}).');
    }
    final url = json?['secure_url'];
    if (url is! String || !url.startsWith('https://')) {
      throw Exception('Upload did not return an image URL.');
    }
    return url;
  }
}

final uploadClientProvider = Provider<UploadClient>((ref) => UploadClient());
