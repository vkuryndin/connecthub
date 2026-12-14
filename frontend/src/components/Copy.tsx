import { Button, IconButton } from '@mui/material';
import ContentCopy from '@mui/icons-material/ContentCopy';
import { copyText } from '../api';
import { useNotify } from '../context';
export function Copy({ value, label = 'Копировать' }: {
    value: string;
    label?: string;
}) {
    const notify = useNotify();
    return <IconButton
            aria-label={label}
            title={label}
            onClick={async () => {
            try {
                await copyText(value);
                notify('Скопировано');
            }
            catch {
                notify('Не удалось скопировать. Выделите текст вручную.', 'error');
            }
        }}>
        <ContentCopy fontSize="small"/>
    </IconButton>;
}
export function CopyButton({ value, label }: {
    value: string;
    label: string;
}) {
    const notify = useNotify();
    return <Button
            variant="contained"
            startIcon={<ContentCopy />}
            onClick={async () => {
            try {
                await copyText(value);
                notify('Скопировано');
            }
            catch {
                notify('Не удалось скопировать. Выделите текст вручную.', 'error');
            }
        }}>
        {label}
    </Button>;
}
