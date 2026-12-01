const path = require('path');
const fs = require('fs');

const uploadsDir = path.join(__dirname, '..', '..', 'uploads');
if (!fs.existsSync(uploadsDir)) {
  fs.mkdirSync(uploadsDir, { recursive: true });
}

let uploadMiddleware;

try {
  const multer = require('multer');

  const storage = multer.diskStorage({
    destination: (req, file, cb) => {
      cb(null, uploadsDir);
    },
    filename: (req, file, cb) => {
      const ext = path.extname(file.originalname || '.jpg').toLowerCase() || '.jpg';
      const safeExt = ['.jpg', '.jpeg', '.png', '.webp'].includes(ext) ? ext : '.jpg';
      const uniqueSuffix = `${Date.now()}_${Math.round(Math.random() * 1e6)}`;
      cb(null, `ARMS_${uniqueSuffix}${safeExt}`);
    }
  });

  const fileFilter = (req, file, cb) => {
    if (!file.mimetype || file.mimetype.startsWith('image/')) {
      cb(null, true);
    } else {
      cb(new Error('Only image files (JPEG, PNG, WEBP) are allowed for accident evidence.'));
    }
  };

  const upload = multer({
    storage,
    fileFilter,
    limits: {
      fileSize: 10 * 1024 * 1024, // 10 MB per photo
      files: 5
    }
  });

  // Accept either `photos` (array) or `photo` / `image` (single/multiple)
  uploadMiddleware = (req, res, next) => {
    const contentType = req.headers['content-type'] || '';
    if (!contentType.includes('multipart/form-data')) {
      return next();
    }
    const handler = upload.any();
    handler(req, res, (err) => {
      if (err) {
        return res.status(400).json({ error: err.message || 'Invalid image upload' });
      }
      next();
    });
  };
} catch (missingMulterErr) {
  // Built-in multipart/form-data fallback parser if `npm install` hasn't been run yet
  uploadMiddleware = (req, res, next) => {
    const contentType = req.headers['content-type'] || '';
    if (!contentType.includes('multipart/form-data')) {
      return next();
    }
    const boundaryMatch = contentType.match(/boundary=(?:"([^"]+)"|([^;]+))/i);
    if (!boundaryMatch) return next();
    const boundary = `--${boundaryMatch[1] || boundaryMatch[2]}`;

    const chunks = [];
    req.on('data', (chunk) => chunks.push(chunk));
    req.on('end', () => {
      try {
        const raw = Buffer.concat(chunks);
        const body = {};
        const files = [];
        const boundaryBuf = Buffer.from(boundary);
        let pos = raw.indexOf(boundaryBuf);

        while (pos !== -1) {
          const start = pos + boundaryBuf.length;
          if (raw.slice(start, start + 2).toString() === '--') break;
          const nextPos = raw.indexOf(boundaryBuf, start);
          if (nextPos === -1) break;

          // Strip leading CRLF and trailing CRLF
          const part = raw.slice(start + 2, nextPos - 2);
          const headerEnd = part.indexOf(Buffer.from('\r\n\r\n'));
          if (headerEnd !== -1) {
            const headerStr = part.slice(0, headerEnd).toString('utf8');
            const contentBuf = part.slice(headerEnd + 4);
            const nameMatch = headerStr.match(/name="([^"]+)"/i);
            const filenameMatch = headerStr.match(/filename="([^"]*)"/i);
            if (filenameMatch && filenameMatch[1]) {
              const ext = path.extname(filenameMatch[1]).toLowerCase() || '.jpg';
              const safeExt = ['.jpg', '.jpeg', '.png', '.webp'].includes(ext) ? ext : '.jpg';
              const savedName = `ARMS_${Date.now()}_${Math.round(Math.random() * 1e6)}${safeExt}`;
              const fullPath = path.join(uploadsDir, savedName);
              fs.writeFileSync(fullPath, contentBuf);
              files.push({
                fieldname: nameMatch ? nameMatch[1] : 'photo',
                originalname: filenameMatch[1],
                filename: savedName,
                path: fullPath,
                size: contentBuf.length
              });
            } else if (nameMatch) {
              body[nameMatch[1]] = contentBuf.toString('utf8');
            }
          }
          pos = nextPos;
        }
        req.body = { ...(req.body || {}), ...body };
        req.files = files;
        next();
      } catch (parseErr) {
        return res.status(400).json({ error: 'Failed to parse multipart upload: ' + parseErr.message });
      }
    });
  };
}

module.exports = {
  uploadMiddleware,
  uploadsDir
};
