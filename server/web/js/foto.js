// Profile photo: read a chosen image, centre-crop it square and scale it to a small JPEG for the server.
const SIZE = 256;

const readDataUrl = (file) => new Promise((resolve, reject) => {
  const reader = new FileReader();
  reader.onload = () => resolve(reader.result);
  reader.onerror = () => reject(reader.error);
  reader.readAsDataURL(file);
});

// The CSP forbids blob: URLs, so the plain-Image fallback goes through a data URL as well.
async function decode(file) {
  if (typeof createImageBitmap === 'function') {
    try {
      const bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' });
      return { source: bitmap, width: bitmap.width, height: bitmap.height };
    } catch { /* e.g. unsupported option or format: use an Image below */ }
  }
  const image = new Image();
  image.src = await readDataUrl(file);
  await image.decode();
  return { source: image, width: image.naturalWidth, height: image.naturalHeight };
}

/** Resolves to the base64 JPEG (without the data: prefix) of a 256x256 centre crop of the file. */
export async function squarePhoto(file) {
  if (!file?.type?.startsWith('image/')) throw new Error('Das ist kein Bild.');
  const { source, width, height } = await decode(file);
  if (!width || !height) throw new Error('Das Bild lässt sich nicht lesen.');
  const side = Math.min(width, height);
  const canvas = document.createElement('canvas');
  canvas.width = SIZE;
  canvas.height = SIZE;
  const context = canvas.getContext('2d');
  context.fillStyle = '#fff'; // transparent PNGs would turn black as JPEG
  context.fillRect(0, 0, SIZE, SIZE);
  context.drawImage(source, (width - side) / 2, (height - side) / 2, side, side, 0, 0, SIZE, SIZE);
  source.close?.();
  const url = canvas.toDataURL('image/jpeg', 0.85);
  const data = url.slice(url.indexOf(',') + 1);
  if (!data) throw new Error('Das Bild lässt sich nicht verkleinern.');
  return data;
}
