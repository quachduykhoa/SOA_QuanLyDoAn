import 'package:flutter/material.dart';

import '../../models/de_tai.dart';
import '../layout/qnu_theme.dart';

class TopicGroups extends StatelessWidget {
  final List<DeTai> topics;
  final String selectedCode;
  final ValueChanged<String> onSelected;
  final IconData icon;

  const TopicGroups({
    super.key,
    required this.topics,
    required this.selectedCode,
    required this.onSelected,
    this.icon = Icons.forum_outlined,
  });

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      const Padding(
        padding: EdgeInsets.all(18),
        child: Text('Nhóm đề tài', style: QnuText.h2),
      ),
      Expanded(
        child: ListView.builder(
          primary: false,
          itemCount: topics.length,
          itemBuilder: (context, i) {
            final t = topics[i];
            final active = selectedCode == t.maDeTai;
            return ListTile(
              selected: active,
              selectedTileColor: const Color(0xFFE4EFFF),
              contentPadding: const EdgeInsets.symmetric(
                horizontal: 16,
                vertical: 6,
              ),
              leading: Icon(
                icon,
                color: active ? QnuColors.navy : QnuColors.textMuted,
              ),
              title: Text(t.maDeTai, style: QnuText.bold),
              subtitle: Text(
                t.tenDeTai,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: QnuText.small,
              ),
              onTap: () => onSelected(t.maDeTai),
            );
          },
        ),
      ),
    ],
  );
}
